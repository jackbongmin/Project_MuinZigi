package com.mujinjigi.domain.analysis.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mujinjigi.domain.analysis.dto.ShelfCheckResponse;
import com.mujinjigi.domain.analysis.service.ShelfCheckService;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 진열대 비교 API 요청을 받는 클래스
 * POST /api/videos/{id}/shelf-checks → 방문마다 칸별로 비교해 저장하고 목록을 돌려줌 / GET → 저장된 비교 결과 목록
 */
@RestController
@RequestMapping("/api/videos/{videoId}/shelf-checks")
public class ShelfCheckController {

    private final ShelfCheckService shelfCheckService;

    public ShelfCheckController(ShelfCheckService shelfCheckService) {
        this.shelfCheckService = shelfCheckService;
    }

    // POST → 201 + 비교 결과 목록. 다시 부르면 이전 결과를 지우고 새로 비교함
    // 없는 영상 404, 방문을 나누기 전이면 409, Jev가 재시도까지 실패하면 502
    @PostMapping
    public ResponseEntity<List<ShelfCheckResponse>> check(@PathVariable Long videoId) {
        List<ShelfCheckResponse> checks = shelfCheckService.check(videoId);
        return ResponseEntity.created(URI.create("/api/videos/" + videoId + "/shelf-checks")).body(checks);
    }

    // GET → 200 + 방문 시각 순 비교 결과 목록
    @GetMapping
    public List<ShelfCheckResponse> findAll(@PathVariable Long videoId) {
        return shelfCheckService.findAll(videoId);
    }
}
