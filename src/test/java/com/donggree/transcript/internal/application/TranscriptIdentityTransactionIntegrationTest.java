package com.donggree.transcript.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.transcript.internal.application.pdf.TranscriptPdfReader;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.donggree.user.internal.application.SchoolEmailMailQueue;
import com.donggree.user.internal.application.SchoolEmailVerificationStore;
import com.donggree.user.internal.application.UserCommandService;
import com.donggree.user.internal.application.UserIdentityServiceImpl;
import com.donggree.user.internal.application.command.UpdateUserInfoCommand;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.enums.MemberType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 실제 서비스 프록시·PostgreSQL로 성적표 저장과 회원 본인 인증의 동시 커밋·롤백 검증. */
@DataJpaTest
@RecordApplicationEvents
@Import({
    TranscriptCommandService.class,
    UserIdentityServiceImpl.class,
    UserCommandService.class,
    JpaAuditingConfig.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TranscriptIdentityTransactionIntegrationTest {
    @Autowired
    private TranscriptCommandService commandService;

    @Autowired
    private UserCommandService userCommandService;

    @Autowired
    private TranscriptRepository transcriptRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private TranscriptPdfReader pdfReader;

    @MockitoBean
    private SchoolEmailVerificationStore schoolEmailVerifications;

    @MockitoBean
    private SchoolEmailMailQueue mailQueue;

    private Long memberId;

    @BeforeEach
    void setUp() {
        Member member = Member.registerKakaoMember("identity-test", "identity@example.com");
        member.completeOnboarding(MemberType.STUDENT, "2023000001", "테스트", LocalDateTime.now());
        memberId = memberRepository.saveAndFlush(member).getId();
    }

    @AfterEach
    void cleanUp() {
        transcriptRepository.deleteAll();
        memberRepository.deleteById(memberId);
    }

    @Test
    void 업로드_서비스가_반환되면_본인_인증과_성적표가_함께_확정된다() {
        upload();
        assertThat(memberRepository.findById(memberId).orElseThrow().isIdentityVerified())
                .isTrue();
        assertThat(transcriptRepository.findByMemberId(memberId)).isPresent();
    }

    @Test
    void 인증_후_트랜잭션이_실패하면_회원_인증과_성적표가_함께_롤백된다() {
        var transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                    upload();
                    assertThat(memberRepository.findById(memberId).orElseThrow().isIdentityVerified())
                            .isTrue();
                    assertThat(transcriptRepository.findByMemberId(memberId)).isPresent();
                    throw new IllegalStateException("저장 후 실패");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("저장 후 실패");
        assertThat(memberRepository.findById(memberId).orElseThrow().isIdentityVerified())
                .isFalse();
        assertThat(transcriptRepository.findByMemberId(memberId)).isEmpty();
    }

    @Test
    void 본인_인증과_동시에_학번을_바꿔도_인증된_학번은_그대로다() {
        var transaction = new TransactionTemplate(transactionManager);
        CompletableFuture<Void> change = transaction.execute(status -> {
            upload();
            var pending = CompletableFuture.runAsync(() -> userCommandService.updateUserInfo(
                    memberId, new UpdateUserInfoCommand(MemberType.STUDENT, "2023000002", "테스트", "닉네임", null)));
            // 인증이 확정되기 전에는 회원 행을 기다린다.
            assertThatThrownBy(() -> pending.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            return pending;
        });

        assertThatThrownBy(() -> change.get(5, TimeUnit.SECONDS))
                .cause()
                .isInstanceOfSatisfying(GeneralException.class, error -> assertThat(error.getCode())
                        .isEqualTo(UserErrorCode.IDENTITY_ALREADY_VERIFIED));
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertThat(member.isIdentityVerified()).isTrue();
        assertThat(member.getStudentId()).isEqualTo("2023000001");
    }

    @Test
    void 성적표를_처음_올렸거나_직접_바꾼_학과가_원래대로_돌아갈_때만_학과_변경을_알린다() {
        upload(1L);
        upload(1L);
        assertThat(departmentEvents())
                .containsExactly(new ReportDepartmentChangedEvent(memberId, 1L, StudentTrack.GENERAL));

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> transcriptRepository
                .findByMemberId(memberId)
                .orElseThrow()
                .changeReportDepartment(2L, null));
        upload(1L);
        assertThat(departmentEvents()).hasSize(2);
        assertThat(transcriptRepository.findByMemberId(memberId).orElseThrow().getReportDepartmentId())
                .isNull();
    }

    private List<ReportDepartmentChangedEvent> departmentEvents() {
        return events.stream(ReportDepartmentChangedEvent.class).toList();
    }

    private void upload() {
        upload(null);
    }

    private void upload(Long departmentId) {
        var data = new TranscriptCreateData(
                memberId,
                "{}",
                2023,
                "재학",
                "학사과정",
                departmentId,
                null,
                null,
                null,
                null,
                0,
                BigDecimal.ZERO,
                1,
                "S1",
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false);
        commandService.createTranscript(data, List.of(), "2023000001", "테스트");
    }
}
