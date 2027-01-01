package com.donggree.transcript.internal.application.query;

import com.donggree.transcript.internal.application.readmodel.TranscriptSnapshot;
import java.util.Optional;

public interface TranscriptViewQueries {
    Optional<TranscriptSnapshot> findByMemberId(Long memberId);
}
