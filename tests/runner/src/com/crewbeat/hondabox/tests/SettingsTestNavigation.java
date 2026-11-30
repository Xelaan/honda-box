package com.crewbeat.hondabox.tests;
import android.app.*;import android.view.*;import com.crewbeat.hondabox.*;
/** Called on the UI thread to follow the same category/card path as a user. */
final class SettingsTestNavigation {
 static View open(Activity activity,String category,String page){
  View root=activity.findViewById(android.R.id.content);
  root.findViewWithTag("settings-category-"+category).performClick();
  View content=activity.findViewById(android.R.id.content);View help=content.findViewWithTag("settings-card-help-"+page);
  View card=content.findViewWithTag("settings-open-"+page);
  (card.isClickable()?card:help).performClick();
  return dialogRoot(activity);
 }
 static View dialogRoot(Activity activity){try{java.lang.reflect.Field f=SettingsActivity.class.getDeclaredField("detail");f.setAccessible(true);return ((Dialog)f.get(activity)).getWindow().getDecorView();}catch(Exception e){throw new AssertionError(e);}}
}
