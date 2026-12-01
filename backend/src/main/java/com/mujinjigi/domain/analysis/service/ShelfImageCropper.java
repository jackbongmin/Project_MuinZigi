package com.mujinjigi.domain.analysis.service;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * 프레임 사진(JPEG)에서 칸 하나만 잘라 새 JPEG로 만들어 주는 클래스
 * 예: 1280x720 프레임 + 칸 (0.5, 0.5, 0.5, 0.5) → 오른쪽 아래 640x360 사진
 * 칸만 보내면 Jev 입력 토큰이 줄고(0단계 측정 약 70%), 다른 칸의 변화에 덜 흔들림. 라이브러리 없이 Java 기본 기능(ImageIO)만 씀
 */
@Component
public class ShelfImageCropper {

    // Jev는 가로·세로가 각각 280px 이상인 사진만 받음 (handoff 6장). 더 작은 칸은 이 크기까지 늘림
    static final int MIN_SIDE = 280;

    public byte[] crop(byte[] image, ShelfSlot slot) {
        if (slot.isWholeImage()) {
            return image;   // 다시 저장하면 JPEG 화질만 떨어지므로 원본을 그대로 씀
        }
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(image));
            if (source == null) {
                throw new IllegalArgumentException("이미지를 읽지 못함 (JPEG·PNG가 아님)");
            }

            // 비율 → 픽셀. 반올림 때문에 사진 밖으로 1px 넘어가지 않게 남은 크기로 자름
            int x = (int) Math.round(slot.x() * source.getWidth());
            int y = (int) Math.round(slot.y() * source.getHeight());
            int width = Math.max(1, Math.min((int) Math.round(slot.width() * source.getWidth()), source.getWidth() - x));
            int height = Math.max(1, Math.min((int) Math.round(slot.height() * source.getHeight()), source.getHeight() - y));

            BufferedImage cropped = enlargeIfSmall(source.getSubimage(x, y, width, height));

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(cropped, "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("칸 자르기 실패: " + slot.name(), e);
        }
    }

    // 짧은 변이 280px보다 작으면 비율을 유지한 채 280px까지 늘림. 늘린다고 정보가 생기지는 않지만 Jev가 거부하지 않음
    private BufferedImage enlargeIfSmall(BufferedImage image) {
        int shortSide = Math.min(image.getWidth(), image.getHeight());
        if (shortSide >= MIN_SIDE) {
            return image;
        }
        double scale = (double) MIN_SIDE / shortSide;
        int width = (int) Math.ceil(image.getWidth() * scale);
        int height = (int) Math.ceil(image.getHeight() * scale);

        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        // 픽셀이 계단처럼 보이지 않게 주변 픽셀을 섞어서 늘림
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return resized;
    }
}
