package com.n3.mebe;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Ranh giới giữa các module. Test đỏ nghĩa là vừa có module dùng module nó không được dùng.
 *
 * <p>Module dưới cần báo cho module trên thì phát event (vd. ProductCreatedEvent) hoặc khai báo interface để
 * module trên cài đặt (vd. VoucherUsage). Thêm module mới thì thêm một dòng vào {@link #ALLOWED}.
 */
@AnalyzeClasses(packages = "com.n3.mebe", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String BASE = "com.n3.mebe.";

    /** Module -> các module nó được dùng, chỉ gồm những module ở các dòng phía trên. */
    private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
            Map.entry("shared", Set.of()),
            Map.entry("notification", Set.of("shared")),
            Map.entry("branch", Set.of("shared")),
            Map.entry("payment", Set.of("shared")),
            Map.entry("voucher", Set.of("shared")),
            Map.entry("user", Set.of("shared")),
            Map.entry("iam", Set.of("shared", "user")),
            Map.entry("catalog", Set.of("shared", "user")),
            Map.entry("inventory", Set.of("shared", "branch", "catalog")),
            Map.entry("order", Set.of("shared", "notification", "payment", "voucher", "user", "catalog", "inventory")),
            Map.entry("wishlist", Set.of("shared", "notification", "user", "catalog", "inventory")),
            Map.entry("auth", Set.of("shared", "notification", "user", "order")));

    /**
     * Repository là chuyện riêng của module. Ngoại lệ: kho cập nhật product.quantity bằng câu UPDATE có điều kiện
     * nên cần thẳng bảng product; iam đọc trạng thái user ở mỗi request.
     */
    private static final Set<String> SHARED_REPOSITORIES = Set.of(
            "inventory -> catalog", "inventory -> branch", "iam -> user");

    @ArchTest
    static final ArchRule modulesOnlyUseAllowedModules = classes().should(dependOnOtherModules(
            "chỉ dùng module được phép", (from, to) -> ALLOWED.getOrDefault(from, Set.of()).contains(module(to))));

    /** Phòng khi ai đó sửa bảng ALLOWED thành vòng. */
    @ArchTest
    static final ArchRule noCycles = slices().matching(BASE + "(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule repositoriesStayInsideTheirModule = classes().should(dependOnOtherModules(
            "không dùng repository của module khác", (from, to) -> !to.getPackageName().contains(".repository")
                    || SHARED_REPOSITORIES.contains(from + " -> " + module(to))));

    /**
     * Entity chỉ giữ id của dữ liệu thuộc module khác, không trỏ thẳng vào entity của nó: tách module ra service riêng
     * thì liên kết đó không còn. Danh sách dưới là phần chưa làm, chỉ được bớt đi (catalog-no-entity, inventory-no-entity).
     */
    private static final Set<String> ENTITIES_STILL_LINKED = Set.of("Review", "WishList", "StockTransferLine", "Warehouse");

    @ArchTest
    static final ArchRule entitiesKeepOnlyIdsOfOtherModules = classes().that().areAnnotatedWith(jakarta.persistence.Entity.class)
            .and(com.tngtech.archunit.base.DescribedPredicate.describe("chưa có trong danh sách chờ",
                    (JavaClass c) -> !ENTITIES_STILL_LINKED.contains(c.getSimpleName())))
            .should(dependOnOtherModules("chỉ giữ id của module khác",
                    (from, to) -> !to.isAnnotatedWith(jakarta.persistence.Entity.class)));

    @ArchTest
    static final ArchRule implementationsStayInsideTheirModule = classes().should(dependOnOtherModules(
            "không dùng class trong gói impl của module khác", (from, to) -> !to.getPackageName().endsWith(".impl")));

    @ArchTest
    static final ArchRule controllersDoNotTouchRepositories = noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    private static ArchCondition<JavaClass> dependOnOtherModules(String description, BiPredicate<String, JavaClass> ok) {
        return new ArchCondition<>(description) {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String from = module(item);
                item.getDirectDependenciesFromSelf().forEach(d -> {
                    String to = module(d.getTargetClass());
                    if (!from.isEmpty() && !to.isEmpty() && !from.equals(to) && !ok.test(from, d.getTargetClass())) {
                        events.add(SimpleConditionEvent.violated(item, d.getDescription()));
                    }
                });
            }
        };
    }

    /** Tên module (com.n3.mebe.order.service... -> order); rỗng nếu class không thuộc module nào. */
    private static String module(JavaClass type) {
        String name = type.getPackageName();
        return name.startsWith(BASE) ? name.substring(BASE.length()).split("\\.")[0] : "";
    }
}
