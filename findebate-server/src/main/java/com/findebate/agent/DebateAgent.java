package com.findebate.agent;

/**
 * 单方辩论 Agent，由框架按接口生成实现。
 */
public interface DebateAgent {

    /**
     * 基于己方材料产出论据。
     *
     * @param ownView 己方材料
     * @return 模型原始输出
     */
    String argue(String ownView);
}
