// 1. Configuration Class: AsyncConfig.java
package com.rikkeipay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;
import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "auditTaskExecutor")
    public Executor auditTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(25);
        executor.setThreadNamePrefix("AuditAsyncThread-");
        executor.initialize();
        // Bọc Executor bằng DelegatingSecurityContextExecutor để truyền SecurityContext sang luồng con
        return new DelegatingSecurityContextExecutor(executor);
    }
}

// 2. Separate Service: AuditLogService.java
package com.rikkeipay.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {

    @Async("auditTaskExecutor")
    public void writeAuditLog(String toAccount, double amount) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String currentUser = (authentication != null) ? authentication.getName() : "Anonymous";
        
        System.out.println("[" + Thread.currentThread().getName() + "] Audit log: transaction initiated by user " + currentUser);
        
        try {
            Thread.sleep(2000); // Giả lập tiến trình ghi Audit Log tốn thời gian
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Audit log process interrupted: " + e.getMessage());
        }
        
        System.out.println("[" + Thread.currentThread().getName() + "] Audit log successfully written to database for transaction to " + toAccount);
    }
}

// 3. Main Service: BankTransactionService.java
package com.rikkeipay.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class BankTransactionService {

    private final AuditLogService auditLogService;

    @Autowired
    public BankTransactionService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    public void executeTransfer(String toAccount, double amount) {
        System.out.println("[" + Thread.currentThread().getName() + "] Core Banking: Transferred " + amount + " to account " + toAccount);
        
        // Gọi phương thức bất đồng bộ từ Service khác qua Spring Proxy
        auditLogService.writeAuditLog(toAccount, amount);
        
        System.out.println("[" + Thread.currentThread().getName() + "] API executeTransfer request finished.");
    }
}