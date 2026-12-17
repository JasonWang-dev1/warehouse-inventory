package com.warehouse.inventory.config;

import com.warehouse.inventory.service.DemoDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final ObjectProvider<DemoDataService> demoDataServiceProvider;

    public DataInitializer(ObjectProvider<DemoDataService> demoDataServiceProvider) {
        this.demoDataServiceProvider = demoDataServiceProvider;
    }

    @Override
    public void run(ApplicationArguments args) {
        DemoDataService service = demoDataServiceProvider.getIfAvailable();
        if (service != null) {
            service.ensureDemoAccount();
            if (service.seedIfEmpty()) {
                log.info("已初始化仓库库存演示数据");
            }
        }
    }
}
