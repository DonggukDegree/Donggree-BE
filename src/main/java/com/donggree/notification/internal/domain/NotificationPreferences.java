package com.donggree.notification.internal.domain;

import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 회원 한 명의 수신 설정 전체(기본값 포함). 알림을 만들지, 기기로 보낼지 판단한다. */
public record NotificationPreferences(Map<NotificationTopic, Boolean> values) {

    private static final LocalTime NIGHT_START = LocalTime.of(21, 0);
    private static final LocalTime NIGHT_END = LocalTime.of(8, 0);

    public NotificationPreferences {
        values = Collections.unmodifiableMap(new EnumMap<>(values));
    }

    public static NotificationPreferences from(List<NotificationSetting> settings) {
        Map<NotificationTopic, Boolean> values = new EnumMap<>(NotificationTopic.class);
        for (NotificationTopic topic : NotificationTopic.values()) {
            values.put(topic, topic.isDefaultOn());
        }
        settings.forEach(setting -> values.put(setting.getKey().getTopic(), setting.isOn()));
        return new NotificationPreferences(values);
    }

    public boolean accepts(NotificationTopic topic) {
        return isOn(NotificationTopic.ALL) && isOn(topic);
    }

    /** 밤 9시부터 아침 8시에는 기기를 울리지 않는다. 알림 목록에는 그대로 남는다. */
    public static boolean allowsPushAt(LocalTime time) {
        return time.isBefore(NIGHT_START) && !time.isBefore(NIGHT_END);
    }

    private boolean isOn(NotificationTopic topic) {
        return values.getOrDefault(topic, topic.isDefaultOn());
    }
}
