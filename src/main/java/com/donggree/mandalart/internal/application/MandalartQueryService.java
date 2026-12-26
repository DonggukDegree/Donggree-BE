package com.donggree.mandalart.internal.application;

import com.donggree.mandalart.internal.application.readmodel.MandalartReadModel;
import com.donggree.mandalart.internal.domain.MandalartRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MandalartQueryService {
    private final MandalartRepository repository;

    @Transactional(readOnly = true)
    public Optional<MandalartReadModel> find(Long memberId) {
        return repository.findById(memberId).map(MandalartReadModel::from);
    }
}
