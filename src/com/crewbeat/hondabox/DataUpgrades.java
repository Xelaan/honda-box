package com.crewbeat.hondabox;
import android.content.*;
/** First-release baseline. Every future data version must provide an explicit sequential migration. */
final class DataUpgrades {
 static final int VERSION=1;
 static void run(Context context){SharedPreferences state=context.getSharedPreferences("data_schema",0);if(!state.contains("version")){if(!state.edit().putInt("version",VERSION).commit())throw new IllegalStateException("Cannot initialize data version");return;}int version=state.getInt("version",1);if(version>VERSION)throw new IllegalStateException("App data requires a newer Honda Box version");while(version<VERSION){migrate(context,version,version+1);if(!state.edit().putInt("version",++version).commit())throw new IllegalStateException("Cannot save upgraded data version");}}
 private static void migrate(Context context,int from,int to){throw new IllegalStateException("Missing data migration "+from+" to "+to);}
 private DataUpgrades(){}
}
