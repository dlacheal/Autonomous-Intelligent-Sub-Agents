package com.aisa.orchestrator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest(classes = OrchestratorApplication.class, properties = "spring.main.lazy-initialization=true")
class ListBeansTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void listBeans() {
        System.out.println("====== BEANS ======");
        for (String name : applicationContext.getBeanDefinitionNames()) {
            if (name.toLowerCase().contains("mapper")) {
                System.out.println(name + " -> " + applicationContext.getBean(name).getClass().getName());
            }
        }
        System.out.println("====== END BEANS ======");
    }
}
