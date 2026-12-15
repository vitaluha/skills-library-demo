#!/usr/bin/env python3
"""Small Linear client for the linear-ticket skill. Standard library only.

    linear.py whoami
    linear.py get ORD-12
    linear.py comment ORD-12 --file comment.md
    linear.py state ORD-12 "In Review"

Reads the API key from LINEAR_API_KEY and never prints it.
"""
import argparse
import json
import os
import sys
import urllib.error
import urllib.request

API = "https://api.linear.app/graphql"

ISSUE_FIELDS = """
  identifier title url description
  state { name }
  team { id key }
  inverseRelations { nodes { type issue { identifier title state { name } } } }
"""


class LinearError(Exception):
    pass


def call(query, variables=None, key=None, opener=urllib.request.urlopen):
    key = key if key is not None else os.environ.get("LINEAR_API_KEY", "")
    if not key:
        raise LinearError("LINEAR_API_KEY is not set")
    body = json.dumps({"query": query, "variables": variables or {}}).encode()
    req = urllib.request.Request(API, data=body, headers={
        "Content-Type": "application/json",
        "Authorization": key,
    })
    try:
        with opener(req, timeout=20) as resp:
            data = json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        raise LinearError(f"Linear returned HTTP {e.code}") from None
    if data.get("errors"):
        raise LinearError("; ".join(err.get("message", "error") for err in data["errors"]))
    return data["data"]


def get_issue(ticket, **kw):
    q = "query($id: String!) { issue(id: $id) {" + ISSUE_FIELDS + "} }"
    issue = call(q, {"id": ticket}, **kw).get("issue")
    if not issue:
        raise LinearError(f"{ticket} was not found")
    return issue


def blockers(issue):
    return [r["issue"] for r in issue["inverseRelations"]["nodes"] if r["type"] == "blocks"]


def format_issue(issue):
    lines = [f"{issue['identifier']}  {issue['title']}",
             f"State: {issue['state']['name']}",
             f"URL: {issue['url']}", ""]
    lines.append(issue.get("description") or "(no description)")
    open_blockers = [b for b in blockers(issue) if b["state"]["name"] not in ("Done", "Canceled")]
    lines += ["", "Blocked by: " + (", ".join(f"{b['identifier']} ({b['state']['name']})" for b in open_blockers) or "nothing")]
    return "\n".join(lines)


def comment(ticket, text, **kw):
    issue = get_issue(ticket, **kw)
    q = "mutation($i: CommentCreateInput!) { commentCreate(input: $i) { success comment { url } } }"
    out = call(q, {"i": {"issueId": issue["identifier"], "body": text}}, **kw)["commentCreate"]
    if not out["success"]:
        raise LinearError("comment was not created")
    return out["comment"]["url"]


def set_state(ticket, name, **kw):
    if name not in ("In Progress", "In Review"):
        raise LinearError('only "In Progress" and "In Review" are allowed')
    issue = get_issue(ticket, **kw)
    q = "query($t: String!) { team(id: $t) { states { nodes { id name } } } }"
    states = call(q, {"t": issue["team"]["id"]}, **kw)["team"]["states"]["nodes"]
    match = [s["id"] for s in states if s["name"] == name]
    if not match:
        raise LinearError(f'team {issue["team"]["key"]} has no state "{name}"')
    q = "mutation($id: String!, $s: String!) { issueUpdate(id: $id, input: {stateId: $s}) { success } }"
    if not call(q, {"id": ticket, "s": match[0]}, **kw)["issueUpdate"]["success"]:
        raise LinearError("state was not changed")
    return get_issue(ticket, **kw)["state"]["name"]


def main(argv=None):
    p = argparse.ArgumentParser(prog="linear.py")
    sub = p.add_subparsers(dest="cmd", required=True)
    sub.add_parser("whoami")
    g = sub.add_parser("get"); g.add_argument("key")
    c = sub.add_parser("comment"); c.add_argument("key"); c.add_argument("--file", required=True)
    s = sub.add_parser("state"); s.add_argument("key"); s.add_argument("name")
    a = p.parse_args(argv)
    try:
        if a.cmd == "whoami":
            v = call("query { viewer { name } organization { name } }")
            print(f"Signed in as {v['viewer']['name']} ({v['organization']['name']})")
        elif a.cmd == "get":
            print(format_issue(get_issue(a.key)))
        elif a.cmd == "comment":
            with open(a.file, encoding="utf-8") as f:
                print("Commented:", comment(a.key, f.read()))
        elif a.cmd == "state":
            print(f"{a.key} is now {set_state(a.key, a.name)}")
    except LinearError as e:
        print(f"linear.py: {e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
