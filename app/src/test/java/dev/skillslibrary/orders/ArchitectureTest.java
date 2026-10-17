package dev.skillslibrary.orders;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import dev.skillslibrary.orders.error.DomainException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** The layering and error-contract rules from docs/CONVENTIONS.md, as tests. */
@AnalyzeClasses(packages = "dev.skillslibrary.orders", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersNeverTouchTheDomainPackage = noClasses()
            .that().resideInAPackage("..api..")
            .should().dependOnClassesThat().resideInAPackage("..domain..")
            .because("controllers never touch repositories, and entities never leave the service layer");

    @ArchTest
    static final ArchRule repositoriesAreUsedOnlyByServices = classes()
            .that().resideInAPackage("..domain..")
            .should().onlyBeAccessed().byAnyPackage("..domain..", "..service..");

    @ArchTest
    static final ArchRule dtosAreRecords = classes()
            .that().resideInAPackage("..api.dto..")
            .should().beRecords();

    @ArchTest
    static final ArchRule exceptionsExtendDomainException = classes()
            .that().areAssignableTo(RuntimeException.class)
            .and().doNotHaveFullyQualifiedName(DomainException.class.getName())
            .should().beAssignableTo(DomainException.class)
            .because("domain exceptions extend DomainException and carry an error code");

    @ArchTest
    static final ArchRule noProblemDetail = noClasses()
            .should().dependOnClassesThat().areAssignableTo(ProblemDetail.class)
            .because("every error is an ApiError");

    @ArchTest
    static final ArchRule noResponseStatusException = noClasses()
            .should().dependOnClassesThat().areAssignableTo(ResponseStatusException.class)
            .because("errors go through DomainException and the one @RestControllerAdvice");

    @ArchTest
    static final ArchRule oneControllerAdvice = classes()
            .that().areAnnotatedWith(RestControllerAdvice.class)
            .should().haveSimpleName("GlobalExceptionHandler")
            .because("there is exactly one @RestControllerAdvice");
}
