package mx.bastekor.flowweaver.config;

import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverRootProperties;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@Configuration
@EnableAspectJAutoProxy
@ComponentScan(basePackages = "mx.bastekor.flowweaver")
@EnableConfigurationProperties({
        FlowWeaverRootProperties.class,
        FlowWeaverFrameProperties.class,
        FlowWeaverBehaviorProperties.class
})
public class FlowWeaverConfig {

    @Bean
    @ConditionalOnMissingBean(FlowWeaverResultHandler.class)
    FlowWeaverResultHandler flowWeaverResultHandler(FlowWeaverFrameProperties frameProperties,
                                                   FlowWeaverTemplateResolver templateResolver) {
        return new LoggingFlowWeaverResultHandler(frameProperties, templateResolver);
    }
}