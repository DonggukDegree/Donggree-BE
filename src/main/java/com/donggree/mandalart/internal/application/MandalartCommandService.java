package com.donggree.mandalart.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.mandalart.internal.application.command.SaveMandalart;
import com.donggree.mandalart.internal.application.exception.MandalartErrorCode;
import com.donggree.mandalart.internal.application.readmodel.MandalartReadModel;
import com.donggree.mandalart.internal.domain.Mandalart;
import com.donggree.mandalart.internal.domain.MandalartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MandalartCommandService {
    private final MandalartRepository repository;

    @Transactional
    public MandalartReadModel save(Long memberId, SaveMandalart command) {
        var current = repository.findById(memberId);
        if (!java.util.Objects.equals(current.map(Mandalart::getVersion).orElse(null), command.version()))
            throw new GeneralException(MandalartErrorCode.STALE);
        var entity = current.orElseGet(() -> new Mandalart(memberId, command.plan()));
        entity.revise(command.plan());
        try {
            return MandalartReadModel.from(repository.saveAndFlush(entity));
        } catch (OptimisticLockingFailureException e) {
            throw new GeneralException(MandalartErrorCode.STALE);
        } catch (DataIntegrityViolationException e) {
            if (current.isPresent()) throw e;
            throw new GeneralException(MandalartErrorCode.STALE);
        }
    }
}
