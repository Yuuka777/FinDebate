package com.findebate.agent;

/**
 * 单视角分析 Agent，由框架按接口生成实现。
 */
public interface PerspectiveAgent {

    /**
     * 按视角分析目标公司，返回模型原始输出。
     *
     * @param brief 本次分析的简报
     * @return 模型输出文本
     */
    String analyze(String brief);
}
