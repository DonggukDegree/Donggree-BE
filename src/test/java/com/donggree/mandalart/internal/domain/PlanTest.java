package com.donggree.mandalart.internal.domain;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PlanTest {
    @Test
    void 목표_크기와_달성_상태를_검증한다() {
        java.util.List<String> row = new ArrayList<>(nCopies(9, "운동"));
        var goals = nCopies(8, row);
        var done = new ArrayList<>(nCopies(64, false));
        var plan = new Plan("pink", "hand", goals, done);
        row.set(1, "");
        done.set(0, true);
        assertThat(plan.goals().getFirst().get(1)).isEqualTo("운동");
        assertThat(plan.done().getFirst()).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "hand", goals, done));
        row.set(1, "가".repeat(17));
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "hand", goals, done));
        row.set(1, "운동");
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "hand", goals, nCopies(63, false)));
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "hand", nCopies(7, row), done));
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "other", goals, done));
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("other", "hand", goals, done));
        row.set(0, "가".repeat(11));
        assertThatIllegalArgumentException().isThrownBy(() -> new Plan("pink", "hand", goals, done));
    }
}
