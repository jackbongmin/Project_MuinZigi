package com.mujinjigi.domain.analysis.entity;

import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

import com.mujinjigi.domain.video.entity.VideoFrame;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 방문 하나의 칸 하나를 before·after 사진으로 비교한 결과를 DB(shelf_checks 테이블)에 저장하는 엔티티
 * 예: 방문 11~19초, 칸 whole, before 10초 프레임, after 20초 프레임 → missing 0.94 (사라진 상품이 있을 확률)
 * 비교를 못 한 경우(빈 프레임이 없음)도 이유와 함께 한 줄 남김. 다음 단계 판정 로직이 "확인 못 함"과 "사라짐 없음"을 구분해야 해서
 */
@Entity
@Table(name = "shelf_checks")
public class ShelfCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 방문을 다시 나누면(가이드 08) 방문이 지워짐. 그 방문의 비교 결과도 의미가 없으므로 DB가 같이 지우게 함
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Visit visit;

    // 설정 파일의 칸 이름 (app.shelf.slots[N].name)
    @Column(nullable = false)
    private String slotName;

    // 문자열로 저장함. 숫자(순서)로 저장하면 값 순서를 바꿀 때 기존 데이터의 뜻이 바뀜
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShelfCheckStatus status;

    // 방문 전 사진. 못 찾았으면 비어 있음
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "before_frame_id")
    private VideoFrame beforeFrame;

    // 방문 후 사진. 못 찾았으면 비어 있음
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "after_frame_id")
    private VideoFrame afterFrame;

    // 아래 칸들은 Jev로 비교했을 때(COMPARED)만 값이 있음
    // 어떤 질문 세트로 물었는지 (s1)
    private String questionSetVersion;

    // Jev가 실제로 답한 모델 이름
    private String model;

    // 입력 토큰 수 (사진 두 장 + 질문). 비용 계산에 씀
    private Integer inputTokens;

    // 질문 이름 → "예"일 확률. 프레임 판단과 같은 이유로 jsonb 한 칸에 담음 (결정 004)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Double> answers;

    protected ShelfCheck() {
    }

    private ShelfCheck(Visit visit, String slotName, ShelfCheckStatus status,
                       VideoFrame beforeFrame, VideoFrame afterFrame) {
        this.visit = visit;
        this.slotName = slotName;
        this.status = status;
        this.beforeFrame = beforeFrame;
        this.afterFrame = afterFrame;
    }

    // Jev로 비교한 결과
    public static ShelfCheck compared(Visit visit, String slotName, VideoFrame beforeFrame, VideoFrame afterFrame,
                                      String questionSetVersion, String model, int inputTokens,
                                      Map<String, Double> answers) {
        ShelfCheck check = new ShelfCheck(visit, slotName, ShelfCheckStatus.COMPARED, beforeFrame, afterFrame);
        check.questionSetVersion = questionSetVersion;
        check.model = model;
        check.inputTokens = inputTokens;
        check.answers = answers;
        return check;
    }

    // 빈 프레임이 없어 비교하지 못한 결과. 찾은 쪽 프레임은 남김
    public static ShelfCheck notCompared(Visit visit, String slotName, ShelfCheckStatus status,
                                         VideoFrame beforeFrame, VideoFrame afterFrame) {
        return new ShelfCheck(visit, slotName, status, beforeFrame, afterFrame);
    }

    public Long getId() {
        return id;
    }

    public Visit getVisit() {
        return visit;
    }

    public String getSlotName() {
        return slotName;
    }

    public ShelfCheckStatus getStatus() {
        return status;
    }

    public VideoFrame getBeforeFrame() {
        return beforeFrame;
    }

    public VideoFrame getAfterFrame() {
        return afterFrame;
    }

    // questionSetVersion·model·inputTokens는 아직 읽는 곳이 없어서 getter를 두지 않음 (DB에서 직접 확인)

    public Map<String, Double> getAnswers() {
        return answers;
    }
}
