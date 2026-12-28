package com.donggree.user.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.FeatureFlags;
import com.donggree.user.internal.application.command.OnboardingCommand;
import com.donggree.user.internal.application.exception.AuthErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.SocialAccount;
import com.donggree.user.internal.domain.SocialAccountRepository;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.MemberType;
import com.donggree.user.internal.domain.enums.SocialProvider;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SocialAccountService {
    private final MemberRepository members;
    private final SocialAccountRepository accounts;
    private final UserCommandService users;
    private final FeatureFlags features;

    @Transactional(readOnly = true)
    public List<SocialProvider> providers(Long memberId) {
        return accounts.findAllByMemberIdOrderById(memberId).stream()
                .map(SocialAccount::getProvider)
                .toList();
    }

    @Transactional
    public Optional<Member> login(SocialIdentity identity) {
        var existing = accounts.findByProviderAndSubject(identity.provider(), identity.subject());
        if (existing.isPresent()) {
            var owner =
                    members.findByIdForUpdate(existing.get().getMemberId()).orElseThrow(SocialAccountService::invalid);
            requireProof(owner.getId(), identity);
            return Optional.of(owner);
        }
        // 구 버전이 마이그레이션 직후 생성한 활성 카카오만 동일 식별값으로 이관한다.
        if (identity.provider() == SocialProvider.KAKAO && identity.subject().matches("[0-9]+")) {
            var legacy = members.findByOauthId(identity.subject()).flatMap(m -> members.findByIdForUpdate(m.getId()));
            if (legacy.isPresent() && identity.subject().equals(legacy.get().getOauthId())) {
                var member = legacy.get();
                if (!providers(member.getId()).contains(SocialProvider.KAKAO))
                    accounts.saveAndFlush(new SocialAccount(member.getId(), identity));
                requireProof(member.getId(), identity);
                return legacy;
            }
        }
        available(identity);
        // 기능을 켜기 전 기존 카카오의 최초 로그인과 온보딩 계약을 유지한다.
        if (!features.isEnabled("social-login") && identity.provider() == SocialProvider.KAKAO)
            return Optional.of(register(identity));
        if (!features.isEnabled("social-writes")) throw invalid();
        return Optional.empty();
    }

    @Transactional
    public Member signup(SocialIdentity identity, OnboardingCommand command, boolean createSeparate) {
        available(identity);
        // 기존 회원은 재인증을 거쳐 직접 연결한다. 별도 가입을 고르기 전에는 회원을 생성하지 않는다.
        if (!createSeparate
                && command.memberType() == MemberType.STUDENT
                && command.studentId() != null
                && !command.studentId().isBlank()
                && members.existsByStudentIdAndNameAndOnboardedAtIsNotNull(
                        command.studentId().trim(), command.name().trim())) {
            throw new GeneralException(AuthErrorCode.SIGNUP_MATCH);
        }
        Member member = register(identity);
        users.completeOnboarding(member.getId(), command);
        return member;
    }

    private Member register(SocialIdentity identity) {
        try {
            if (identity.provider() == SocialProvider.KAKAO) members.releaseRetiredKakao(identity.subject());
            Member member = members.saveAndFlush(Member.registerSocialMember(identity));
            accounts.saveAndFlush(new SocialAccount(member.getId(), identity));
            return member;
        } catch (DataIntegrityViolationException ex) {
            throw conflict();
        }
    }

    @Transactional(readOnly = true)
    public Long verifiedOwner(SocialIdentity proof, Long expected) {
        var account = accounts.findByProviderAndSubject(proof.provider(), proof.subject())
                .orElseThrow(SocialAccountService::invalid);
        if (expected != null && !expected.equals(account.getMemberId())) throw invalid();
        var owner = members.findById(account.getMemberId()).orElseThrow(SocialAccountService::invalid);
        if (!owner.hasCompletedOnboarding() || owner.isSuspended(LocalDateTime.now())) throw invalid();
        return owner.getId();
    }

    // 같은 회원의 연결과 해제, 탈퇴는 같은 회원 행에서 직렬화한다.
    @Transactional
    public Member confirm(
            Long ownerId, SocialIdentity proof, SocialProvider provider, SocialIdentity candidate, Long removeId) {
        Member owner = members.findByIdForUpdate(ownerId).orElseThrow(SocialAccountService::invalid);
        if (!owner.hasCompletedOnboarding() || owner.isSuspended(LocalDateTime.now()) || proof.provider() == provider)
            throw invalid();
        requireProof(ownerId, proof);
        if (removeId != null) {
            var target = accounts.findById(removeId).orElseThrow(SocialAccountService::invalid);
            if (!target.getMemberId().equals(ownerId) || target.getProvider() != provider) throw invalid();
            accounts.delete(target);
            if (provider == SocialProvider.KAKAO) owner.forgetKakao();
        } else {
            if (candidate == null || candidate.provider() != provider) throw invalid();
            available(candidate);
            if (providers(ownerId).contains(provider)) throw conflict();
            try {
                if (provider == SocialProvider.KAKAO) members.releaseRetiredKakao(candidate.subject());
                accounts.saveAndFlush(new SocialAccount(ownerId, candidate));
                owner.mirrorKakao(candidate);
            } catch (DataIntegrityViolationException ex) {
                throw conflict();
            }
        }
        return owner;
    }

    @Transactional(readOnly = true)
    public Long removalId(Long memberId, SocialProvider provider) {
        return accounts.findAllByMemberIdOrderById(memberId).stream()
                .filter(a -> a.getProvider() == provider)
                .map(SocialAccount::getId)
                .findFirst()
                .orElseThrow(SocialAccountService::invalid);
    }

    private void requireProof(Long id, SocialIdentity proof) {
        if (accounts.findAllByMemberIdOrderById(id).stream().noneMatch(a -> a.matches(proof))) throw invalid();
    }

    private void available(SocialIdentity identity) {
        if (accounts.findByProviderAndSubject(identity.provider(), identity.subject())
                .isPresent()) throw conflict();
        if (accounts.restricted(identity.provider().name(), identity.subject(), LocalDateTime.now())) throw invalid();
    }

    @Transactional
    public void saveSession(Long id, SocialIdentity proof, String token) {
        var current = members.findByIdForUpdate(id).orElseThrow(SocialAccountService::invalid);
        if (current.isSuspended(LocalDateTime.now())) throw invalid();
        requireProof(id, proof);
        current.updateRefreshToken(token);
    }

    private static GeneralException conflict() {
        return new GeneralException(AuthErrorCode.SOCIAL_CONFLICT);
    }

    private static GeneralException invalid() {
        return new GeneralException(AuthErrorCode.INVALID_SOCIAL_FLOW);
    }
}
