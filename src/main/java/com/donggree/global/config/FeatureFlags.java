package com.donggree.global.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 기능 플래그. 아직 출시하지 않은 서비스를 운영에서 숨긴다.
 *
 * <p>새 서비스는 application.yml {@code app.features}에 {@code 이름: ${FEATURE_이름:false}}를 추가하고, 로컬·QA에서만
 * 환경변수로 켠다. 컨트롤러·스케줄러 전체를 숨길 때는
 * {@code @ConditionalOnProperty(prefix = "app.features", name = "이름", havingValue = "true")}, 코드 안 분기는
 * {@link #isEnabled(String)}를 쓴다. 출시 PR에서 기본값을 true로 바꾸고, 안정화 뒤 플래그와 분기를 지운다.
 *
 * @param features 서비스 이름별 켜짐 여부. 없는 이름은 꺼진 것으로 본다
 */
@org.springframework.modulith.NamedInterface("api")
@ConfigurationProperties(prefix = "app")
public record FeatureFlags(Map<String, Boolean> features) {

    public FeatureFlags {
        features = features == null ? Map.of() : Map.copyOf(features);
    }

    public boolean isEnabled(String name) {
        return Boolean.TRUE.equals(features.get(name));
    }
}
