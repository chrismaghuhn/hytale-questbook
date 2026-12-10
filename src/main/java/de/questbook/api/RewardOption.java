package de.questbook.api;

import com.hypixel.hytale.server.core.Message;

/** One row under a reward in the quest book (a choice option or a possible loot drop). */
public record RewardOption(String iconItem, Message text) {
}
