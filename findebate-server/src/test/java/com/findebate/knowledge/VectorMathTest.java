package com.findebate.knowledge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 向量编码与相似度测试。
 */
class VectorMathTest {

    /**
     * 验证编码后可原样解码。
     */
    @Test
    void shouldRoundTripVector() {
        float[] source = {0.1f, -0.25f, 0.75f};
        float[] decoded = VectorMath.fromBase64(VectorMath.toBase64(source));
        assertEquals(source.length, decoded.length);
        assertEquals(0.1f, decoded[0], 1e-6);
        assertEquals(-0.25f, decoded[1], 1e-6);
    }

    /**
     * 验证相同向量相似度为 1，正交为 0。
     */
    @Test
    void shouldComputeCosine() {
        float[] left = {1f, 0f};
        assertEquals(1.0, VectorMath.cosine(left, left), 1e-9);
        assertEquals(0.0, VectorMath.cosine(left, new float[]{0f, 1f}), 1e-9);
    }

    /**
     * 验证维度不一致返回 0。
     */
    @Test
    void shouldReturnZeroForMismatchedDimension() {
        assertEquals(0.0, VectorMath.cosine(new float[]{1f}, new float[]{1f, 2f}), 1e-9);
        assertTrue(VectorMath.fromBase64(null).length == 0);
    }
}
