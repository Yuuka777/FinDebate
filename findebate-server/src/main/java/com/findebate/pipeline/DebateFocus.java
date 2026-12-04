package com.findebate.pipeline;

import com.findebate.model.vo.PerspectiveVO;

/**
 * 分歧判定结果。
 *
 * @param triggered     是否触发辩论
 * @param triggerReason 触发原因
 * @param focus         争议焦点文本
 * @param highView      高分视角，作为多方材料
 * @param lowView       低分视角，作为空方材料
 */
public record DebateFocus(boolean triggered, String triggerReason, String focus,
                          PerspectiveVO highView, PerspectiveVO lowView) {

    /**
     * 构造未触发的结果。
     *
     * @return 未触发结果
     */
    public static DebateFocus notTriggered() {
        return new DebateFocus(false, null, null, null, null);
    }
}
