package com.fpolizzi.smartlead;

import com.fpolizzi.smartlead.config.RequiredProdSettingsCheck;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Created by fpolizzi on 10/7/26
 */
@SpringBootApplication
public class SmartLeadApp {
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(SmartLeadApp.class);
        application.addListeners(new RequiredProdSettingsCheck());
        application.run(args);
    }
}
