package com.freddyold.fstaffcore.gui;

/**
 * One on/off setting shown in the config GUI: the exact path in config.yml
 * and the label shown to the admin. Keeping path+label together here means
 * adding a new toggle is a one-line change in ConfigSchema, nothing else.
 */
public record ConfigToggle(String configPath, String displayName) {
}
