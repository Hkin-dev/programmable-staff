package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.content.ContentRules;

/** Price per installed slot. Derived triggers inherit the base chant. */
public record RuneCost(int mana, int chantTicks) {
    public static final RuneCost FREE = new RuneCost(0, 0);

    public RuneCost triggered() {
        return new RuneCost(Math.addExact(mana, ContentRules.INSTANCE.triggerMana()), chantTicks);
    }

    public String signedChant() {
        return chantTicks > 0 ? "+" + chantTicks : Integer.toString(chantTicks);
    }
}
