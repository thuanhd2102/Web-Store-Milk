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
 * <p>Module dưới cần báo cho module trên thì phát event (vd. ProductCreatedEvent) hoặc khai báo interface trong gói api để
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
     * Những chỗ còn đi thẳng vào bên trong module khác. Chỉ được bớt đi, không thêm:
     * catalog, wishlist gỡ ở mục catalog-no-entity; inventory gỡ ở stock-owner và inventory-no-entity.
     */
    private static final Map<String, Set<String>> NOT_YET_THROUGH_API = Map.of(
            "catalog -> user", Set.of("User", "IUserService"),
            "wishlist -> user", Set.of("User", "IUserService"),
            "wishlist -> catalog", Set.of("Product", "IProductService", "ProductMapper", "ProductResponse"),
            "inventory -> catalog", Set.of("Product", "IProductRepository"),
            "inventory -> branch", Set.of("Branch", "IBranchRepository"));

    @ArchTest
    static final ArchRule modulesOnlyUseAllowedModules = classes().should(dependOnOtherModules(
            "chỉ dùng module được phép", (from, to) -> ALLOWED.getOrDefault(from, Set.of()).contains(module(to))));

    /** Phòng khi ai đó sửa bảng ALLOWED thành vòng. */
    @ArchTest
    static final ArchRule noCycles = slices().matching(BASE + "(*)..").should().beFreeOfCycles();

    /** Cửa chính của module là gói api. Bên trong (service, entity, repository...) đổi thế nào module khác không cần biết. */
    @ArchTest
    static final ArchRule modulesTalkThroughApi = classes().should(dependOnOtherModules(
            "chỉ gọi vào gói api của module khác", (from, to) -> module(to).equals("shared")
                    || to.getPackageName().equals(BASE + module(to) + ".api")
                    || NOT_YET_THROUGH_API.getOrDefault(from + " -> " + module(to), Set.of()).contains(to.getSimpleName())));

    /** api mà lộ entity ra thì cửa chính cũng như không. */
    @ArchTest
    static final ArchRule apiDoesNotExposeInternals = noClasses().that().resideInAPackage(BASE + "*.api")
            .should().dependOnClassesThat(com.tngtech.archunit.base.DescribedPredicate.describe("nằm bên trong một module",
                    (JavaClass c) -> !module(c).isEmpty() && !module(c).equals("shared") && !c.getPackageName().endsWith(".api")));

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
