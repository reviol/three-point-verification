package example.tpv.scenarios;

import example.tpv.components.InteractionComponents;
import example.tpv.components.Interactions;
import org.citrusframework.dsl.TestActionSupport;
import org.citrusframework.junit.jupiter.spring.CitrusSpringSupport;
import org.citrusframework.spring.config.CitrusSpringConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;

/** What every scenario shares: the Citrus runtime and the interaction components. */
@CitrusSpringSupport
@ContextConfiguration(classes = {CitrusSpringConfig.class, InteractionComponents.class})
abstract class ThreePointTest implements TestActionSupport {

    @Autowired
    protected Interactions interactions;
}
