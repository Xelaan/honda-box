package com.crewbeat.hondabox;
import android.app.AlertDialog;import android.view.View;import android.view.Window;
/** Keeps Android's transient navigation/taskbar out of Honda Box screens. */
final class AppWindowStyle {
 static int flags(boolean night){return View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
 static void hideDock(Window window){if(window!=null){View decor=window.getDecorView();decor.setSystemUiVisibility(decor.getSystemUiVisibility()|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}}
 static AlertDialog show(AlertDialog dialog){dialog.show();hideDock(dialog.getWindow());return dialog;}
 private AppWindowStyle(){}
}
