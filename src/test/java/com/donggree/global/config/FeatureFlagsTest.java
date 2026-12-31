package com.donggree.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class FeatureFlagsTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(FlagConfig.class);

    @Test
    void 설정에서_켠_플래그만_켜진다() {
        runner.withPropertyValues("app.features.cafeteria=true", "app.features.study=false")
                .run(context -> {
                    FeatureFlags flags = context.getBean(FeatureFlags.class);
                    assertThat(flags.isEnabled("cafeteria")).isTrue();
                    assertThat(flags.isEnabled("study")).isFalse();
                    assertThat(flags.isEnabled("unknown")).isFalse();
                });
    }

    @Test
    void 운영에서_간편_로그인을_기본으로_제공한다() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> {
                    FeatureFlags flags = context.getBean(FeatureFlags.class);
                    for (String key : java.util.List.of("social-login", "google-login", "naver-login")) {
                        assertThat(flags.isEnabled(key)).isTrue();
                    }
                });
    }

    @Test
    void 운영에서도_제공자별로_로그인을_끌_수_있다() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=prod", "FEATURE_NAVER_LOGIN=false")
                .run(context -> {
                    FeatureFlags flags = context.getBean(FeatureFlags.class);
                    assertThat(flags.isEnabled("social-login")).isTrue();
                    assertThat(flags.isEnabled("google-login")).isTrue();
                    assertThat(flags.isEnabled("naver-login")).isFalse();
                });
    }

    @Test
    void 플래그가_없으면_모두_꺼진다() {
        runner.run(context -> assertThat(context.getBean(FeatureFlags.class).isEnabled("cafeteria"))
                .isFalse());
    }

    @Test
    void 꺼진_플래그의_빈은_등록되지_않는다() {
        runner.withUserConfiguration(HiddenServiceConfig.class)
                .run(context -> assertThat(context).doesNotHaveBean("hiddenService"));
        runner.withUserConfiguration(HiddenServiceConfig.class)
                .withPropertyValues("app.features.cafeteria=true")
                .run(context -> assertThat(context).hasBean("hiddenService"));
    }

    @Configuration
    @EnableConfigurationProperties(FeatureFlags.class)
    static class FlagConfig {}

    @Configuration
    static class HiddenServiceConfig {

        @Bean
        @ConditionalOnProperty(prefix = "app.features", name = "cafeteria", havingValue = "true")
        String hiddenService() {
            return "cafeteria";
        }
    }
}
