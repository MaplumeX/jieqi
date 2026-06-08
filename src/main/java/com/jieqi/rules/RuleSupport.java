package com.jieqi.rules;

import com.jieqi.domain.Color;
import com.jieqi.domain.Pos;

final class RuleSupport {
    private RuleSupport() {
    }

    static boolean inPalace(Color color, Pos pos) {
        if (pos.x() < 3 || pos.x() > 5) {
            return false;
        }
        return color == Color.RED ? pos.y() >= 7 && pos.y() <= 9 : pos.y() >= 0 && pos.y() <= 2;
    }
}
