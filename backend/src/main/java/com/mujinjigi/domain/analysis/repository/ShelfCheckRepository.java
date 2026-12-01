package com.mujinjigi.domain.analysis.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mujinjigi.domain.analysis.entity.ShelfCheck;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * shelf_checks 테이블에서 진열대 비교 결과를 저장·조회·삭제하는 저장소
 * 예: findAllWithFrames(69) → 영상 69번의 방문별·칸별 비교 결과를 방문 시각 순으로 (방문·전후 프레임까지 쿼리 한 번에)
 */
public interface ShelfCheckRepository extends JpaRepository<ShelfCheck, Long> {

    // 응답에 방문 시각과 전후 프레임 시각이 필요해서 같이 읽음 (N+1 방지, 판단 조회와 같은 방법)
    // 비교를 못 한 결과는 프레임이 비어 있을 수 있어서 left join을 씀
    @Query("""
            select c from ShelfCheck c
            join fetch c.visit v
            left join fetch c.beforeFrame
            left join fetch c.afterFrame
            where v.video.id = :videoId
            order by v.startSec, c.id
            """)
    List<ShelfCheck> findAllWithFrames(Long videoId);

    // 다시 비교할 때 이전 결과를 지움. 트랜잭션 안에서 불러야 함
    void deleteByVisitVideoId(Long videoId);
}
