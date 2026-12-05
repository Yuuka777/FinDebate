package com.findebate.knowledge;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;

/**
 * 向量编码与相似度计算。
 */
public final class VectorMath {

    /**
     * 工具类禁止实例化。
     */
    private VectorMath() {
    }

    /**
     * 把向量编码为 Base64，float 数组比 JSON 小数节省约四分之三空间。
     *
     * @param vector 向量
     * @return Base64 字符串
     */
    public static String toBase64(float[] vector) {
        ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) {
            buffer.putFloat(value);
        }
        return Base64.getEncoder().encodeToString(buffer.array());
    }

    /**
     * 把向量编码为小端 float32 字节数组，供 Redis 向量索引使用。
     *
     * @param vector 向量
     * @return 字节数组
     */
    public static byte[] toBytes(float[] vector) {
        ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) {
            buffer.putFloat(value);
        }
        return buffer.array();
    }

    /**
     * 解码 Base64 向量。
     *
     * @param text Base64 字符串
     * @return 向量，无法解码时返回空数组
     */
    public static float[] fromBase64(String text) {
        if (text == null || text.isBlank()) {
            return new float[0];
        }
        byte[] bytes = Base64.getDecoder().decode(text);
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        float[] vector = new float[bytes.length / Float.BYTES];
        for (int index = 0; index < vector.length; index++) {
            vector[index] = buffer.getFloat();
        }
        return vector;
    }

    /**
     * 计算余弦相似度。
     *
     * @param left  向量一
     * @param right 向量二
     * @return 相似度，维度不一致时返回 0
     */
    public static double cosine(float[] left, float[] right) {
        if (left.length == 0 || left.length != right.length) {
            return 0;
        }
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int index = 0; index < left.length; index++) {
            dot += (double) left[index] * right[index];
            leftNorm += (double) left[index] * left[index];
            rightNorm += (double) right[index] * right[index];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }
}
