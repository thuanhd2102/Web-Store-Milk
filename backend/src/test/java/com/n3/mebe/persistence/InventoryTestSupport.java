package com.n3.mebe.persistence;

import com.n3.mebe.branch.service.StaffBranchScope;
import com.n3.mebe.branch.service.BranchService;
import com.n3.mebe.inventory.service.StockAdminService;
import com.n3.mebe.inventory.service.StockLedger;
import com.n3.mebe.inventory.service.StockTransferService;
import com.n3.mebe.inventory.service.WarehouseAccess;
import com.n3.mebe.inventory.service.WarehouseService;
import com.n3.mebe.inventory.service.impl.StockService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;

/** Module kho thật trên H2, kèm một kho online. */
final class InventoryTestSupport {

    @TestConfiguration
    @Import({StockLedger.class, StockService.class, StockAdminService.class, StockTransferService.class,
            WarehouseService.class, WarehouseAccess.class, StaffBranchScope.class, BranchService.class})
    static class Config {
        @Bean
        Clock clock() {
            return Clock.systemDefaultZone();
        }
    }

    private InventoryTestSupport() {
    }

    static void reset(JdbcTemplate jdbc) {
        for (String table : new String[]{"stock_transfer_line", "stock_transfer", "stock_movement", "stock_level",
                "warehouse", "staff_branch", "branch"}) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    static int onlineWarehouse(JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO warehouse (code, name, is_online_source, is_active, created_at, [version]) "
                + "VALUES ('ONLINE', 'Kho online', TRUE, TRUE, CURRENT_TIMESTAMP, 0)");
        return jdbc.queryForObject("SELECT warehouse_id FROM warehouse WHERE code = 'ONLINE'", Integer.class);
    }

    /** Tồn kho online lấy theo product.quantity, như migration V7. */
    static void syncLevels(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM stock_level");
        jdbc.update("INSERT INTO stock_level (warehouse_id, product_id, on_hand, min_stock) "
                + "SELECT w.warehouse_id, p.product_id, p.quantity, 0 FROM product p CROSS JOIN warehouse w");
    }
}
