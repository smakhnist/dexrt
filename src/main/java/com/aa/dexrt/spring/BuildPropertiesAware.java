package com.aa.dexrt.spring;

import java.util.Properties;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

@Component
public class BuildPropertiesAware implements ApplicationContextAware {
    private ApplicationContext context;

    public BuildProperties getBuildProperties() {
        try {
            return context.getBean(BuildProperties.class);
        } catch (NoSuchBeanDefinitionException e) {
            return new BuildProperties(new Properties());
        }
    }

    @Override
    public void setApplicationContext(ApplicationContext ac) throws BeansException {
        context = ac;
    }
}