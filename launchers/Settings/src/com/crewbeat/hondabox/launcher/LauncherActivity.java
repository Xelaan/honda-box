package com.crewbeat.hondabox.launcher;
/** Opens Settings directly; no source command or service start. */
public final class LauncherActivity extends android.app.Activity {
    @Override public void onCreate(android.os.Bundle state){super.onCreate(state);
        try{startActivity(new android.content.Intent().setComponent(new android.content.ComponentName("com.crewbeat.hondabox","com.crewbeat.hondabox.Settings")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));}
        catch(android.content.ActivityNotFoundException e){android.widget.Toast.makeText(this,getResources().getConfiguration().locale.getLanguage().equals("ru")?"Установите актуальную версию Honda Box Service":"Install the latest Honda Box Service",android.widget.Toast.LENGTH_LONG).show();}
        finally{finish();}
    }
}
