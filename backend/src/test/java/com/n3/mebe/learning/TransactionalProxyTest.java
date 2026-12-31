package com.n3.mebe.learning;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Bài học: @Transactional làm việc nhờ một object bọc ngoài (proxy), không phải nhờ phép thuật trong hàm.
 * Đọc từ trên xuống. Không cần DB: transaction ở đây là giả, chỉ ghi lại lúc nào mở, commit, rollback.
 */
@SpringJUnitConfig(TransactionalProxyTest.Config.class)
class TransactionalProxyTest {

    static class Shop {

        @Transactional
        public boolean save() {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }

        /** Gọi hàm của chính mình: this là object thật, không phải lớp bọc. */
        public boolean saveThroughThis() {
            return save();
        }

        @Transactional
        public void failUnchecked() {
            throw new IllegalStateException("hết hàng");
        }

        @Transactional
        public void failChecked() throws IOException {
            throw new IOException("mất mạng");
        }

        @Transactional(rollbackFor = Exception.class)
        public void failCheckedWithRollback() throws IOException {
            throw new IOException("mất mạng");
        }
    }

    @Autowired Shop shop;
    @Autowired List<String> log;

    @BeforeEach
    void clear() {
        log.clear();
    }

    @Test
    void beanIsAWrapperAroundTheRealObject() {
        assertThat(AopUtils.isAopProxy(shop)).isTrue();
        assertThat(shop.getClass()).isNotEqualTo(Shop.class);
        assertThat(AopUtils.getTargetClass(shop)).isEqualTo(Shop.class);
    }

    @Test
    void callFromOutside_goesThroughTheWrapper() {
        assertThat(shop.save()).isTrue();
        assertThat(log).containsExactly("begin", "commit");
    }

    @Test
    void callThroughThis_skipsTheWrapper_soNoTransaction() {
        assertThat(shop.saveThroughThis()).isFalse();
        assertThat(log).isEmpty();
    }

    @Test
    void objectMadeWithNew_hasNoWrapperAtAll() {
        assertThat(new Shop().save()).isFalse();
    }

    @Test
    void onlyUncheckedExceptionsRollBackByDefault() {
        assertThatThrownBy(shop::failUnchecked).isInstanceOf(IllegalStateException.class);
        assertThat(log).containsExactly("begin", "rollback");

        log.clear();
        assertThatThrownBy(shop::failChecked).isInstanceOf(IOException.class);
        assertThat(log).as("checked exception: vẫn COMMIT").containsExactly("begin", "commit");

        log.clear();
        assertThatThrownBy(shop::failCheckedWithRollback).isInstanceOf(IOException.class);
        assertThat(log).containsExactly("begin", "rollback");
    }

    @Configuration
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Config {

        @Bean
        Shop shop() {
            return new Shop();
        }

        @Bean
        List<String> log() {
            return new ArrayList<>();
        }

        @Bean
        AbstractPlatformTransactionManager transactionManager(List<String> log) {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                    log.add("begin");
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                    log.add("commit");
                }

                @Override
                protected void doRollback(DefaultTransactionStatus status) {
                    log.add("rollback");
                }
            };
        }
    }
}
