package com.n3.mebe.shared.config;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

@AnalyzeClasses(packages = "com.n3.mebe", importOptions = ImportOption.DoNotIncludeTests.class)
class ScheduledJobsTest {

    /** sendDue tự giữ chỗ từng mail nên nhiều instance cùng chạy là cố ý. */
    @ArchTest
    static final ArchRule jobsAreLocked = methods().that().areAnnotatedWith(Scheduled.class).and().doNotHaveName("sendDue")
            .should().beAnnotatedWith(SchedulerLock.class)
            .because("chạy nhiều instance thì job không khoá sẽ chạy trùng");
}
