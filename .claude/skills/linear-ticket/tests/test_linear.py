"""Offline tests for linear.py: no network, no key. Run: python3 -m unittest discover -s .claude/skills/linear-ticket/tests"""
import io
import json
import os
import sys
import unittest
import urllib.error

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "scripts"))
import linear  # noqa: E402

ISSUE = {"identifier": "ORD-12", "title": "Get one order by id", "url": "https://linear.app/x/issue/ORD-12",
         "description": "## Acceptance criteria\n- 404 ORDER_NOT_FOUND", "state": {"name": "Todo"},
         "team": {"id": "t1", "key": "ORD"},
         "inverseRelations": {"nodes": [
             {"type": "blocks", "issue": {"identifier": "ORD-3", "title": "x", "state": {"name": "Done"}}},
             {"type": "related", "issue": {"identifier": "ORD-4", "title": "y", "state": {"name": "Todo"}}}]}}


class Resp(io.BytesIO):
    def __enter__(self): return self
    def __exit__(self, *a): return False


def opener_for(*payloads, seen=None):
    queue = list(payloads)
    def opener(req, timeout=None):
        if seen is not None:
            seen.append(req)
        return Resp(json.dumps(queue.pop(0)).encode())
    return opener


class LinearTest(unittest.TestCase):
    def test_missing_key_is_an_error_not_a_prompt(self):
        with self.assertRaisesRegex(linear.LinearError, "LINEAR_API_KEY is not set"):
            linear.call("query { viewer { name } }", key="")

    def test_sends_key_as_header_and_never_in_body(self):
        seen = []
        linear.call("query { viewer { name } }", key="lin_api_secret",
                    opener=opener_for({"data": {"viewer": {"name": "x"}}}, seen=seen))
        self.assertEqual(seen[0].get_header("Authorization"), "lin_api_secret")
        self.assertNotIn(b"lin_api_secret", seen[0].data)

    def test_graphql_errors_raise(self):
        with self.assertRaisesRegex(linear.LinearError, "bad id"):
            linear.call("q", key="k", opener=opener_for({"errors": [{"message": "bad id"}]}))

    def test_http_error_hides_body(self):
        def opener(req, timeout=None):
            raise urllib.error.HTTPError(linear.API, 401, "no", {}, io.BytesIO(b"key=lin_api_secret"))
        with self.assertRaises(linear.LinearError) as e:
            linear.call("q", key="k", opener=opener)
        self.assertEqual(str(e.exception), "Linear returned HTTP 401")

    def test_unknown_ticket(self):
        with self.assertRaisesRegex(linear.LinearError, "ORD-99 was not found"):
            linear.get_issue("ORD-99", key="k", opener=opener_for({"data": {"issue": None}}))

    def test_format_lists_only_open_blockers(self):
        text = linear.format_issue(ISSUE)
        self.assertIn("Blocked by: nothing", text)
        self.assertIn("404 ORDER_NOT_FOUND", text)

    def test_open_blocker_is_shown(self):
        issue = json.loads(json.dumps(ISSUE))
        issue["inverseRelations"]["nodes"][0]["issue"]["state"]["name"] = "In Progress"
        self.assertIn("Blocked by: ORD-3 (In Progress)", linear.format_issue(issue))

    def test_state_change_is_limited(self):
        with self.assertRaisesRegex(linear.LinearError, "only"):
            linear.set_state("ORD-12", "Done", key="k", opener=opener_for())

    def test_state_change_uses_the_teams_state_id(self):
        seen = []
        op = opener_for({"data": {"issue": ISSUE}},
                        {"data": {"team": {"states": {"nodes": [{"id": "s9", "name": "In Review"}]}}}},
                        {"data": {"issueUpdate": {"success": True}}},
                        {"data": {"issue": dict(ISSUE, state={"name": "In Review"})}}, seen=seen)
        self.assertEqual(linear.set_state("ORD-12", "In Review", key="k", opener=op), "In Review")
        self.assertEqual(json.loads(seen[2].data)["variables"], {"id": "ORD-12", "s": "s9"})


if __name__ == "__main__":
    unittest.main()
