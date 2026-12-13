package com.freddyold.fstaffcore.gui;

import org.bukkit.inventory.InventoryHolder;

/**
 * Every custom GUI this plugin creates implements this, purely so
 * VanishContainerPeekListener (and anything else that reacts to
 * InventoryOpenEvent in the future) can tell "this is one of our own
 * menus" apart from "this is a real world container" with one check,
 * instead of hardcoding a list of holder classes that's guaranteed to go
 * stale the next time a new GUI gets added.
 *
 * This exists because of a real crash: the container-peek feature opened
 * its own read-only clone via Player#openInventory, which fires
 * InventoryOpenEvent again, which the same listener caught and treated as
 * "another container to peek-substitute" - opening a clone of the clone,
 * forever, once per tick, until the server died. Any GUI holder that
 * forgets to implement this marker would be silently vulnerable to the
 * same bug the moment a vanished player opens it.
 */
public interface FStaffGuiHolder extends InventoryHolder {
}
