package com.mujinjigi.domain.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * 2단계 · 09 (진열대 전후 비교)
 * ShelfImageCropper가 칸 위치대로 자르고, 작은 칸은 Jev가 받는 크기(280px)까지 늘리는지 확인하는 테스트
 * 왼쪽 절반은 빨강, 오른쪽 절반은 파랑인 1280x720 사진을 만들어 씀
 */
class ShelfImageCropperTest {

    private final ShelfImageCropper cropper = new ShelfImageCropper();

    @Test
    void 칸_위치대로_자른다() throws IOException {
        byte[] cropped = cropper.crop(redLeftBlueRight(), new ShelfSlot("right", 0.5, 0.5, 0.5, 0.5));

        BufferedImage image = read(cropped);
        assertThat(image.getWidth()).isEqualTo(640);
        assertThat(image.getHeight()).isEqualTo(360);
        // 오른쪽 아래를 잘랐으므로 가운데 픽셀이 파랑임 (JPEG라 값이 조금 달라질 수 있어 범위로 확인)
        Color center = new Color(image.getRGB(320, 180));
        assertThat(center.getBlue()).isGreaterThan(200);
        assertThat(center.getRed()).isLessThan(50);
    }

    @Test
    void 작은_칸은_짧은_변을_280px까지_늘린다() throws IOException {
        // 1280x720의 10% → 128x72. 짧은 변 72 → 280으로 늘리면 비율을 유지해 498x280
        byte[] cropped = cropper.crop(redLeftBlueRight(), new ShelfSlot("small", 0, 0, 0.1, 0.1));

        BufferedImage image = read(cropped);
        assertThat(image.getHeight()).isEqualTo(280);
        assertThat(image.getWidth()).isEqualTo(498);
    }

    @Test
    void 화면_전체_칸은_원본을_그대로_돌려준다() throws IOException {
        byte[] original = redLeftBlueRight();

        assertThat(cropper.crop(original, new ShelfSlot("whole", 0, 0, 1, 1))).isSameAs(original);
    }

    @Test
    void 사진_밖으로_나가는_칸은_만들_수_없다() {
        assertThatThrownBy(() -> new ShelfSlot("over", 0.6, 0, 0.5, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ShelfSlot("zero", 0, 0, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ShelfSlot(" ", 0, 0, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 이미지가_아니면_예외를_던진다() {
        assertThatThrownBy(() -> cropper.crop("not an image".getBytes(), new ShelfSlot("half", 0, 0, 0.5, 0.5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private byte[] redLeftBlueRight() throws IOException {
        BufferedImage image = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, 640, 720);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(640, 0, 640, 720);
        graphics.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    private BufferedImage read(byte[] image) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(image));
    }
}
