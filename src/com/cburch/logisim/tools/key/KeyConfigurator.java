/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools.key;

import com.cburch.logisim.data.AttributeSet;

public interface KeyConfigurator {
	public KeyConfigurator clone();
	public KeyConfigurationResult keyEventReceived(KeyConfigurationEvent event);

	default boolean isPending() { return false; }
	default String getPendingDisplay(AttributeSet attrs) { return null; }
	default boolean isPendingValid(AttributeSet attrs) { return true; }
	default void cancelPending() { }
}
