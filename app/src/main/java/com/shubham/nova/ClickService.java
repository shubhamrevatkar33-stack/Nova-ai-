package com.shubham.nova;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.*;
public class ClickService extends AccessibilityService {
  static ClickService me; static long armedUntil;
  @Override protected void onServiceConnected() { me = this; }
  @Override public void onDestroy() { me = null; super.onDestroy(); }
  @Override public void onInterrupt() {}
  @Override public void onAccessibilityEvent(AccessibilityEvent e) {
    if (System.currentTimeMillis() > armedUntil) return;
    AccessibilityNodeInfo root = getRootInActiveWindow();
    if (root == null) return;
    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send"))
      if (n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { armedUntil = 0; return; }
  }
}
