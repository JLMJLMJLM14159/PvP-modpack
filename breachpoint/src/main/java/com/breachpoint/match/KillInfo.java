package com.breachpoint.match;

import com.breachpoint.core.Side;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/** One line of the kill feed. killer is null for deaths nobody caused (falling out, the charge). */
public record KillInfo(@Nullable String killer, @Nullable Side killerSide, String victim, Side victimSide, Component weapon, boolean headshot) {}
