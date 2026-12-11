package com.crewbeat.hondabox;

import android.Manifest;
import com.crewbeat.vehicle.api.VehicleDataClient;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** User preferences, grouped by intent. Preferences are applied immediately; no CAN writes. */
public final class SettingsActivity extends Activity {
    private DuduSettingsUi ui;
    private ThemeController themes;
    private StockOverlaySettings stock;
    private ObdSettings obd;
    private JsonExport obdExport;private BackupRestoreUi backup;
    private BackgroundSetupGuide guide;
    private Dialog detail;
    private String detailKey;
    private MiniWidget widgetDraft;
    private int category, revision;
    private boolean resumed, rebuilding;
    private ScrollView content;
    private LinearLayout page;
    private View vehicleInfoTile;private TextView connection,obdAdapterName;private View connectionLight,obdAdapterLight;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){
        if(!resumed)return;
        if(ui.night!=ThemeSettings.resolve(SettingsActivity.this).palette.night||revision!=I18n.revision())build();
        updateStatus();themes.update();handler.postDelayed(this,1000);
    }};
    private static final int[] TITLES={R.string.settings_display,R.string.settings_climate,R.string.settings_sound,R.string.settings_vehicle,R.string.settings_system,R.string.settings_about};
    private static final String[] ICONS={"display","climate","sound","vehicle","system","about"};
    private String t(int id){return I18n.t(id);}
    @Override public void onCreate(Bundle state){super.onCreate(state);themes=new ThemeController(this,this::build);if(state!=null){category=state.getInt("category",0);detailKey=state.getString("detail");if(state.containsKey("miniDraft"))widgetDraft=MiniWidget.draft(state.getBundle("miniDraft"));}else{category=Math.max(0,Math.min(5,getIntent().getIntExtra("settingsCategory",0)));detailKey=getIntent().getStringExtra("settingsDetail");}build();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("category",category);b.putString("detail",detailKey);if(widgetDraft!=null)b.putBundle("miniDraft",widgetDraft.bundle());}
    private void build(){
        obdAdapterName=null;obdAdapterLight=null;vehicleInfoTile=null;String reopen=detailKey;int scroll=content==null?0:content.getScrollY();int dialogScroll=0;
        if(detail!=null){ScrollView s=detail.findViewById(android.R.id.content).findViewWithTag("settings-dialog-scroll");if(s!=null)dialogScroll=s.getScrollY();}
        rebuilding=true;closeDetail();if(ui!=null)ui.close();ui=new DuduSettingsUi(this);revision=I18n.revision();
        getWindow().setStatusBarColor(ui.bg);getWindow().setNavigationBarColor(ui.night?Color.BLACK:Color.WHITE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(ui.night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root=ui.column();root.setBackgroundColor(ui.bg);
        LinearLayout main=new LinearLayout(this);main.setOrientation(getResources().getConfiguration().screenWidthDp<600?1:0);root.addView(main,new LinearLayout.LayoutParams(-1,0,1));
        boolean narrow=getResources().getConfiguration().screenWidthDp<600;
        LinearLayout nav=ui.column();if(narrow)nav.setOrientation(LinearLayout.HORIZONTAL);nav.setPadding(ui.dp(24),ui.dp(16),ui.dp(14),ui.dp(8));
        for(int i=0;i<TITLES.length;i++){final int index=i;LinearLayout item=ui.row();item.setTag("settings-category-"+ICONS[i]);item.setPadding(ui.dp(36),ui.dp(8),ui.dp(12),ui.dp(8));item.setMinimumHeight(Math.max(ui.touchTarget(),ui.dp(56)));item.setBackground(ui.ripple(category==i?ui.card:ui.bg,14));item.setSelected(category==i);item.setContentDescription(t(TITLES[i]));item.setFocusable(true);item.addView(ui.icon(ICONS[i],ui.text,28));TextView title=ui.text(t(TITLES[i]),23,ui.text);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.leftMargin=ui.dp(22);item.addView(title,tp);item.setOnClickListener(v->{category=index;detailKey=null;content=null;build();});LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(narrow?ui.dp(210):-1,-2);ip.bottomMargin=ui.dp(4);nav.addView(item,ip);}
        View navigation;if(narrow){HorizontalScrollView tabs=new HorizontalScrollView(this);tabs.setHorizontalScrollBarEnabled(false);tabs.addView(nav);navigation=tabs;}else{ScrollView sidebar=new ScrollView(this);sidebar.setVerticalScrollBarEnabled(false);sidebar.addView(nav);navigation=sidebar;}LinearLayout rail=ui.column();rail.addView(navigation,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout statusLine=ui.row(),statusContent=ui.row();statusLine.setPadding(ui.dp(44),ui.dp(8),ui.dp(18),ui.dp(12));
        connectionLight=new View(this);statusContent.addView(connectionLight,new LinearLayout.LayoutParams(ui.dp(8),ui.dp(8)));
        connection=ui.text("",15,ui.muted);connection.setTag("settings-service-status");LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2,1);sp.leftMargin=ui.dp(12);statusContent.addView(connection,sp);
        statusContent.addView(ui.restartAction(()->{try{BackgroundSettings.restart(this);updateStatus();}catch(RuntimeException e){ProbeState.INSTANCE.log("SERVICE RESTART ERROR: "+e);Toast.makeText(this,t(R.string.settings_unavailable),Toast.LENGTH_SHORT).show();}}));
        statusLine.addView(statusContent,new LinearLayout.LayoutParams(-2,-2));rail.addView(statusLine,new LinearLayout.LayoutParams(-1,-2));
        main.addView(rail,new LinearLayout.LayoutParams(narrow?-1:ui.dp(Math.min(420,getResources().getConfiguration().screenWidthDp*.26f)),narrow?ui.dp(124):-1));
        content=new ScrollView(this);content.setVerticalScrollBarEnabled(false);content.setHorizontalScrollBarEnabled(false);content.setTag("settings-content");content.setFillViewport(true);page=ui.column();page.setPadding(ui.layoutDp(16),ui.dp(28),ui.layoutDp(24),ui.dp(24));content.addView(page);main.addView(content,new LinearLayout.LayoutParams(narrow?-1:0,narrow?0:-1,1));
        int screenWidth=getResources().getConfiguration().screenWidthDp,screenHeight=getResources().getConfiguration().screenHeightDp;
        boolean ultraWide=SettingsSectionArt.fits(screenWidth,screenHeight);
        if(ultraWide){int artWidth=Math.round(SettingsSectionArt.widthDp(screenWidth,screenHeight)*getResources().getDisplayMetrics().density);main.addView(new SettingsSectionArt(this,category,ui.night),new LinearLayout.LayoutParams(artWidth,-1));}
        LinearLayout heading=ui.row();TextView title=ui.text(t(TITLES[category]),34,ui.text);heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));if(!ultraWide){heading.setGravity(Gravity.TOP);title.setPadding(0,ui.dp(narrow?12:28),0,0);heading.addView(new SettingsSectionArt(this,category,ui.night,true),new LinearLayout.LayoutParams(ui.dp(narrow?Math.min(140,screenWidth*.28f):Math.min(280,screenWidth*.24f)),ui.dp(narrow?80:144)));}ui.add(page,heading);
        switch(category){case 0:appearance();break;case 1:climate();break;case 2:sound();break;case 3:vehicle();break;case 4:system();break;default:about();}
        setContentView(root);updateStatus();
        content.post(()->content.scrollTo(0,scroll));rebuilding=false;if(reopen!=null){openDetail(reopen);if(detail!=null){final int y=dialogScroll;ScrollView s=detail.findViewById(android.R.id.content).findViewWithTag("settings-dialog-scroll");if(s!=null)s.post(()->s.scrollTo(0,y));}}
    }
    private String on(boolean value){return t(value?R.string.settings_on:R.string.settings_off);}
    private boolean singleSwitch(String key){return "climate-large".equals(key)||"volume".equals(key)||"vehicle-menu".equals(key)||"compatibility".equals(key);}
    private Boolean enabledSetting(String key){switch(key){
        case "mini-widget":return MiniWidget.enabled(this);
        case "climate-large":return ClimateOverlay.enabled(this);case "climate-strip":return ClimateStripOverlay.enabled(this);
        case "volume":return VolumeOverlay.enabled(this);case "track":return TrackOverlay.enabled(this);case "source":return SourceOverlay.enabled(this);
        case "players":return AudioSourceController.enabled(this);case "vehicle-menu":return CarMenuOverlay.enabled(this);
        case "compatibility":return AccordCompatibility.enabled(this);case "background":return BackgroundSettings.autoStart(this);default:return null;
    }}
    private void settingEnabled(String key,boolean on){switch(key){
        case "mini-widget":
            if(on){
                MiniWidget saved=MiniWidget.read(this);
                if(saved.scope!=MiniWidget.ALL&&!MiniWidgetVisibility.hasAccess(this)){
                    saved.appPage=true;widgetDraft=saved;openDetail(key);return;
                }
                if(!MiniWidget.positioned(this)||!Settings.canDrawOverlays(this)){openDetail(key);return;}
            }
            MiniWidget.prefs(this).edit().putBoolean("enabled",on).apply();VehicleDataAccess.get(this);
            if(on)MiniWidgetOverlay.request(this,null);else notifyOverlay();
            build();return;
        case "climate-large":ClimateOverlay.enabled(this,on);break;case "climate-strip":ClimateStripOverlay.enabled(this,on);break;
        case "volume":VolumeOverlay.options(this,on,false);break;case "track":TrackOverlay.enabled(this,on);break;case "source":SourceOverlay.enabled(this,on);break;
        case "players":AudioSourceController.enabled(this,on);break;case "vehicle-menu":CarMenuOverlay.enabled(this,on);break;
        case "compatibility":AccordCompatibility.enabled(this,on);break;case "background":BackgroundSettings.autoStart(this,on);break;
        default:throw new IllegalArgumentException(key);
    }notifyOverlay();build();}
    private int cardHelpText(String key){switch(key){case "players":return R.string.settings_players_help;case "aux-playback":return R.string.aux_playback_notes;case "track":return R.string.settings_track_help;case "climate-strip":return R.string.settings_compact_climate_notes;case "source":return R.string.source_popup_notes;default:return 0;}}
    private int cardHelpTitle(String key){switch(key){case "players":return R.string.settings_players_short;case "aux-playback":return R.string.settings_aux_playback_short;case "track":return R.string.settings_track_short;case "climate-strip":return R.string.settings_compact_climate;case "source":return R.string.settings_audio_source;default:throw new IllegalArgumentException(key);}}
    private void tile(String key,int title,String value,String art){
        Runnable help=singleSwitch(key)?()->openDetail(key):cardHelpText(key)!=0?()->openDetail("help:"+key):null;
        Boolean enabled=enabledSetting(key);if(enabled==null){tiles(ui.tile("settings-open-"+key,t(title),value,art,()->openDetail(key),help));return;}
        tiles(ui.toggleTile("settings-open-"+key,t(title),enabled,art,singleSwitch(key)?null:()->openDetail(key),on->settingEnabled(key,on),help));
    }
    private void settingHelp(LinearLayout body,int explanation){TextView text=ui.text(t(explanation),20,ui.text);text.setTag("settings-help-text");text.setTextIsSelectable(true);text.setLineSpacing(ui.dp(4),1);ui.add(body,text);}
    private void primary(LinearLayout body,String key,String tag,int title,int help){ui.primaryRow(body,tag,t(title),enabledSetting(key),help==0?null:t(help),on->settingEnabled(key,on),previewExtra(key)==null?null:()->{LinearLayout text=ui.column();settingHelp(text,help);ui.showInformation(t(title),text,null,previewButton(key));});}

    private LinearLayout tileRow;private boolean secondTile;
    private void tiles(View tile){
        boolean wide=getResources().getConfiguration().screenWidthDp>=900;
        if(!wide){ui.add(page,tile);return;}
        if(tileRow==null||!secondTile){tileRow=ui.row();tileRow.setGravity(Gravity.TOP);ui.add(page,tileRow);tileRow.addView(tile,new LinearLayout.LayoutParams(0,-2,1));View empty=new View(this);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,1,1);ep.leftMargin=ui.dp(DuduSettingsUi.GRID_GAP);tileRow.addView(empty,ep);secondTile=true;}else{tileRow.removeViewAt(1);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=ui.dp(DuduSettingsUi.GRID_GAP);tileRow.addView(tile,lp);secondTile=false;}
    }
    private void section(int name){tileRow=null;TextView title=ui.text(t(name),22,ui.text);title.setPadding(0,ui.dp(12),0,ui.dp(10));ui.add(page,title);}
    private String themeName(){String mode=ThemeSettings.mode(this);return t(ThemeSettings.DAY.equals(mode)?R.string.ui_day:ThemeSettings.NIGHT.equals(mode)?R.string.ui_night:ThemeSettings.SYSTEM.equals(mode)?R.string.theme_system:R.string.settings_solar);}
    private void appearance(){tileRow=null;section(R.string.settings_appearance_short);tile("theme",R.string.settings_day_night,themeName(),"display");tile("accent",R.string.accent_title,"","sound");section(R.string.language);tile("language",R.string.language,I18n.language(this).equals("en")?"English":I18n.language(this).equals("ru")?"Русский":t(R.string.system_language),null);}
    private void climate(){tileRow=null;section(R.string.settings_climate_panels);tile("climate-large",R.string.settings_large_climate,on(ClimateOverlay.enabled(this)),"climate");tile("climate-strip",R.string.settings_compact_climate,on(ClimateStripOverlay.enabled(this)),"climate");section(R.string.settings_access);tile("permission",R.string.settings_overlay_permission_title,t(Settings.canDrawOverlays(this)?R.string.ui_permission_granted:R.string.ui_permission_not_granted),null);}
    private void sound(){tileRow=null;section(R.string.settings_playback);tile("players",R.string.settings_players_short,on(AudioSourceController.enabled(this)),"sound");tile("aux",R.string.settings_aux,SourceSettings.auxName(this),null);tile("aux-playback",R.string.settings_aux_playback_short,t(returnLabel()),null);section(R.string.settings_overlays_short);tile("volume",R.string.settings_volume_popup,on(VolumeOverlay.enabled(this)),"sound");tile("track",R.string.settings_track_short,on(TrackOverlay.enabled(this)),null);tile("source",R.string.settings_audio_source,on(SourceOverlay.enabled(this)),null);}
    private void vehicle(){tileRow=null;section(R.string.settings_vehicle_display);tile("mini-widget",R.string.mini_title,"",null);tile("vehicle-menu",R.string.settings_car_menu,on(CarMenuOverlay.enabled(this)),"vehicle");tile("compatibility",R.string.settings_compatibility,on(AccordCompatibility.enabled(this)),"vehicle");tile("overview-alerts",R.string.overview_alert_title,t(R.string.overview_alert_summary),"vehicle");tile("gps",R.string.gps_title,t(R.string.gps_summary),"vehicle");tiles(ui.tile("settings-tracks",t(R.string.obd_tracks),I18n.language(this).equals("ru")?"Запись маршрутов и показателей поездки":"Record routes and trip readings","history",this::tracksSettings));tiles(ui.tile("settings-fuel-reminders",t(R.string.fuel_reminders_title),t(R.string.fuel_reminders_summary),"fuel",()->FuelReminderSettings.show(this,ui)));tiles(ui.tile("settings-trip-summary",I18n.language(this).equals("ru")?"Итоги поездки":"Trip summary",I18n.language(this).equals("ru")?"Время, расстояние и стоимость после остановки двигателя":"Time, distance and cost after engine off","history",()->TripSummaryOverlay.settings(this,ui)));section(R.string.obd_connection_section);obdAdapterTile();tile("obd-calculation",R.string.obd_calculation_profile,t(R.string.obd_calculated),null);vehicleInfoTile=ui.tile("settings-open-obd-info",t(R.string.settings_obd_vehicle_info),"", "vehicle",()->startActivity(new Intent(this,CarInfoActivity.class)));ui.add(page,vehicleInfoTile);updateObdAdapter();}
    private void system(){
        tileRow=null;
        tiles(ui.tile("settings-backup",I18n.language(this).equals("ru")?"Резервная копия":"Backup and restore",I18n.language(this).equals("ru")?"Настройки, ТО и поездки":"Settings, service and trips","history",()->{if(backup==null)backup=new BackupRestoreUi(this);backup.show(ui);}));
        tile("guides",R.string.setup_guides,t(R.string.settings_boot_wake),null);
        section(R.string.settings_service);
        tile("background",R.string.background_operation,on(BackgroundSettings.autoStart(this)),"system");
        tile("stock",R.string.stock_title,t(R.string.settings_shizuku),null);
        tile("permission",R.string.settings_overlay_permission_title,t(Settings.canDrawOverlays(this)?R.string.ui_permission_granted:R.string.ui_permission_not_granted),null);
        tile("usage-access",R.string.settings_usage_access_title,usageAccessStatus(),null);
    }
    private String usageAccessStatus(){
        return t(MiniWidgetVisibility.hasAccess(this)?R.string.ui_permission_granted:R.string.ui_permission_not_granted);
    }
    private String appVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){return "—";}}
    private void about(){tileRow=null;section(R.string.settings_information);tile("about",R.string.settings_about_app,"Honda Box · "+appVersion(),"vehicle");tile("hardware",R.string.settings_supported_hardware,t(R.string.settings_hardware_subtitle),null);tiles(ui.tile("settings-open-debug",t(R.string.debug_title),t(R.string.settings_diagnostics),null,()->startActivity(new Intent(this,DebugActivity.class))));}
    private int returnLabel(){switch(AuxPlaybackSettings.onReturn(this)){case ALWAYS_PLAY:return R.string.aux_return_always;case IF_AUTO_PAUSED:return R.string.aux_return_if_paused;default:return R.string.aux_return_nothing;}}
    private void obdAdapterTile(){
        FrameLayout card=(FrameLayout)ui.tile("settings-open-obd",t(R.string.obd_adapter),"",null,()->openDetail("obd"));
        LinearLayout labels=(LinearLayout)card.getChildAt(0),line=ui.row();line.setPadding(0,ui.dp(7),0,0);
        obdAdapterLight=new View(this);LinearLayout.LayoutParams dot=new LinearLayout.LayoutParams(ui.dp(8),ui.dp(8));dot.rightMargin=ui.dp(9);line.addView(obdAdapterLight,dot);
        obdAdapterName=ui.text("",20,ui.muted);obdAdapterName.setTag("settings-obd-current-adapter");obdAdapterName.setSingleLine(true);obdAdapterName.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(obdAdapterName,new LinearLayout.LayoutParams(0,-2,1));labels.addView(line);tiles(card);updateObdAdapter();
    }
    private static final int GPS_PERMISSION=746;
    private void tracksSettings(){boolean ru=I18n.language(this).equals("ru");android.content.SharedPreferences prefs=getSharedPreferences("gps",0);LinearLayout body=ui.column();
        ui.toggleRow(body,"gps-tracks",ru?"Записывать треки поездок":"Record trip tracks",prefs.getBoolean("tracks",false),ru?"Сохранять координаты и показатели с точками маршрута. Треки связаны с историей поездок и входят в резервную копию. Требуется включить GPS.":"Save coordinates and readings with route points. Tracks belong to trip history and are included in backups. Requires GPS enabled.",on->prefs.edit().putBoolean("tracks",on).apply());
        ui.add(body,ui.button(ru?"Настройки GPS":"GPS settings",false,()->openDetail("gps")));ui.show(t(R.string.obd_tracks),body,null);
    }
    private void gpsControls(LinearLayout body){
        android.content.SharedPreferences prefs=getSharedPreferences("gps",0);
        ui.toggleRow(body,"gps-enabled",t(R.string.gps_enabled),prefs.getBoolean("enabled",false),t(R.string.gps_help),on->{
            if(on&&checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},GPS_PERMISSION);return;}
            prefs.edit().putBoolean("enabled",on).apply();VehicleDataAccess.get(this).refreshGps();
        });
        ui.toggleRow(body,"gps-fallback",t(R.string.gps_fallback),prefs.getBoolean("fallback",false),t(R.string.gps_fallback_help),on->{prefs.edit().putBoolean("fallback",on).apply();VehicleDataAccess.get(this).refreshGps();});
        boolean ru=I18n.language(this).equals("ru");
        ui.toggleRow(body,"gps-background",ru?"Геолокация в фоновом сервисе":"Background service location",prefs.getBoolean("background",false),ru?"Нужно разрешение «Всегда» и включённые данные GPS. Работает без открытого приложения.":"Requires Allow all the time permission and GPS data enabled. Works without the app open.",on->{prefs.edit().putBoolean("background",on).apply();VehicleDataAccess.get(this).refreshGps();if(on){BackgroundSettings.activate(this);Intent service=new Intent(this,ProbeService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(service);else startService(service);}});
        ui.add(body,ui.button(ru?"Разрешение геолокации: всегда":"Location permission: allow all the time",false,()->{if(Build.VERSION.SDK_INT==29)requestPermissions(new String[]{android.Manifest.permission.ACCESS_BACKGROUND_LOCATION},747);else startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}));
        ui.add(body,ui.button(t(R.string.gps_settings),false,()->startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))));
    }
    private void updateObdAdapter(){if(obdAdapterName==null)return;
        VehicleDataClient client=VehicleDataAccess.get(this);VehicleDataClient.Snapshot s=client.snapshot();if(vehicleInfoTile!=null)vehicleInfoTile.setVisibility(!s.demo&&s.phase==VehicleDataClient.Phase.LIVE?View.VISIBLE:View.GONE);String selected=client.selectedDeviceId();boolean chosen=selected!=null&&!selected.isEmpty();
        String name=chosen?(s.deviceName==null||s.deviceName.trim().isEmpty()?selected:s.deviceName):t(R.string.obd_connection_types);obdAdapterName.setText(name);obdAdapterLight.setVisibility(chosen?View.VISIBLE:View.GONE);
        int color=ui.muted;if(!s.demo){if(s.problem!=VehicleDataClient.Problem.NONE)color=0xFFD66A6A;else switch(s.phase){case LIVE:color=0xFF59A876;break;case CONNECTING:case DISCOVERING:case RETRYING:color=0xFFE4A249;break;default:break;}}
        obdAdapterLight.setBackground(ui.shape(color,4));int status=getResources().getIdentifier("obd_"+(s.demo?"demo_banner":"state_"+s.phase.name().toLowerCase(java.util.Locale.US)),"string",getPackageName());String description=status==0?s.phase.name():t(status);if(s.problem!=VehicleDataClient.Problem.NONE){int error=getResources().getIdentifier("obd_error_"+s.problem.name().toLowerCase(java.util.Locale.US),"string",getPackageName());if(error!=0)description+=" · "+t(error);}obdAdapterName.setContentDescription(name+(chosen?" · "+description:""));
    }
    private void updateStatus(){updateObdAdapter();if(connection!=null){ProbeState.Snapshot s=ProbeState.INSTANCE.overlaySnapshot();boolean connected=s.running&&s.connected;connection.setText(t(connected?R.string.settings_connected:s.running?R.string.settings_connecting:R.string.settings_stopped));connectionLight.setBackground(ui.shape(connected?0xFF59A876:0xFFD66A6A,4));connectionLight.setContentDescription(connection.getText());}}
    void trackDialog(Dialog d){if(!ui.dialogs.contains(d))ui.dialogs.add(d);}
    private void closeDetail(){if(obd!=null){obd.close();obd=null;}if(detail!=null){Dialog previous=detail;detail=null;previous.dismiss();}if(stock!=null){stock.close();stock=null;}if(guide!=null){guide.close();guide=null;}}
    private void openDetail(String key){
        if("mini-widget".equals(key)){
            closeDetail();detailKey=key;
            if(widgetDraft==null)widgetDraft=MiniWidget.read(this);
            final Dialog[] editor={null};
            editor[0]=new MiniWidgetEditor(this,ui,widgetDraft).show(()->{
                if(detail!=editor[0])return;
                detail=null;detailKey=null;widgetDraft=null;if(!rebuilding)build();
            });
            detail=editor[0];return;
        }
        if("android-media".equals(key))key="track";
        closeDetail();detailKey=key;LinearLayout body=ui.column();int title;boolean cardHelp=key.startsWith("help:");
        if(cardHelp){key=key.substring(5);title=cardHelpTitle(key);settingHelp(body,cardHelpText(key));}
        else switch(key){
            case "gps":title=R.string.gps_title;gpsControls(body);break;
            case "overview-alerts":title=R.string.overview_alert_title;
                ui.toggleRow(body,"overview-alert-service",t(R.string.overview_alert_service),OverviewAlerts.enabled(this,"service"),t(R.string.overview_alert_service_help),on->OverviewAlerts.set(this,"service",on));
                ui.toggleRow(body,"overview-alert-mil",t(R.string.overview_alert_mil),OverviewAlerts.enabled(this,"mil"),t(R.string.overview_alert_mil_help),on->OverviewAlerts.set(this,"mil",on));break;
            case "theme":title=R.string.settings_day_night;themeControls(body);break;
            case "accent":title=R.string.accent_title;accentChoices(body);break;
            case "language":title=R.string.language;languageChoices(body);break;
            case "climate-large":title=R.string.settings_large_climate;settingHelp(body,R.string.settings_popup_climate_notes);break;
            case "climate-strip":title=R.string.settings_compact_climate;stripControls(body);break;
            case "volume":title=R.string.settings_volume_popup;settingHelp(body,R.string.settings_volume_help);break;
            case "track":title=R.string.settings_track_short;primary(body,"track","track-enabled",R.string.track_popup,R.string.settings_track_help);androidTrackControls(body);break;
            case "source":title=R.string.settings_audio_source;primary(body,"source","source-enabled",R.string.ui_show_source_on_change_3,R.string.source_popup_notes);CheckBox off=toggle(body,"source-keep-off",R.string.source_keep_off,SourceOverlay.keepVisibleWhenOff(this),R.string.source_keep_off_notes,v->SourceOverlay.keepVisibleWhenOff(this,v));off.setEnabled(SourceOverlay.enabled(this));break;
            case "players":title=R.string.settings_players_short;primary(body,"players","players-enabled",R.string.ui_open_player_on_source_change,R.string.settings_players_help);toggle(body,"hide-player-aux",R.string.hide_player_on_aux,SourceSettings.hideOnAux(this),R.string.settings_hide_aux_help,v->SourceSettings.hideOnAux(this,v));break;
            case "aux":title=R.string.settings_aux;auxName(body);break;
            case "aux-playback":title=R.string.settings_aux_playback_short;toggle(body,"aux-pause-android",R.string.aux_pause_android,AuxPlaybackSettings.pauseOnLeave(this),R.string.aux_playback_notes,v->AuxPlaybackSettings.pauseOnLeave(this,v));ui.add(body,ui.heading(t(R.string.aux_return_playback),t(R.string.aux_playback_notes)));String[] choices={t(R.string.aux_return_always),t(R.string.aux_return_if_paused),t(R.string.aux_return_nothing)};choiceList(body,"aux-return",choices,AuxPlaybackSettings.onReturn(this).ordinal(),i->{AuxPlaybackSettings.onReturn(this,AuxPlaybackPolicy.ReturnAction.values()[i]);build();});break;

            case "vehicle-menu":title=R.string.settings_car_menu;settingHelp(body,R.string.ui_three_lines_from_the_vehicle);break;
            case "obd-calculation":title=R.string.obd_calculation_profile;ui.add(body,new CalculationSettings(this,()->{closeDetail();detailKey=null;build();}).controls());break;
            case "obd":title=R.string.obd_adapter;obd=new ObdSettings(this);ui.add(body,obd.controls());break;
            case "compatibility":title=R.string.settings_compatibility;settingHelp(body,R.string.accord_compatibility_notes);break;
            case "permission":title=R.string.settings_overlay_permission_title;ui.add(body,ui.heading(t(Settings.canDrawOverlays(this)?R.string.ui_permission_granted:R.string.ui_permission_not_granted),t(R.string.settings_overlay_permission_notes)));ui.add(body,ui.button(t(R.string.ui_allow_display_over_other_apps),true,()->launch(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())))));break;
            case "usage-access":
                title=R.string.settings_usage_access_title;
                ui.add(body,ui.text(usageAccessStatus(),20,ui.text));
                ui.add(body,ui.text(t(R.string.settings_usage_access_notes),18,ui.muted));
                Button manage=ui.button(t(R.string.setup_open_system),true,()->MiniWidgetVisibility.openUsageSettings(this));
                manage.setTag("settings-manage-usage-access");ui.add(body,manage);
                break;
            case "background":title=R.string.background_operation;background(body);break;
            case "stock":title=R.string.stock_title;stock=new StockOverlaySettings(this);ui.add(body,stock.controls());stock.start();break;
            case "hardware":title=R.string.settings_supported_hardware;supportedHardware(body);break;
            case "guides":title=R.string.setup_guides;guide=new BackgroundSetupGuide(this);View guides=guide.controls();ui.add(body,guides);break;
            default:title=R.string.settings_about_app;TextView version=ui.text(t(R.string.settings_app_version)+": "+appVersion(),20,ui.text);version.setTag("settings-app-version");ui.add(body,version);TextView date=ui.text(t(R.string.settings_build_date)+": "+BuildInfo.DATE,17,ui.muted);date.setTag("settings-build-date");ui.add(body,date);settingHelp(body,R.string.settings_about_help);ui.add(body,ui.text("© "+BuildInfo.DATE.substring(0,4)+" Alex Naymushin",17,ui.muted));ui.add(body,ui.text("MiSans · Xiaomi",16,ui.muted));break;
        }
        final Dialog[] opened={null};
        Runnable closed=()->{if(detail!=opened[0])return;detail=null;detailKey=null;if(obd!=null){obd.close();obd=null;}if(stock!=null){stock.close();stock=null;}if(guide!=null){guide.close();guide=null;}if(!rebuilding)build();};opened[0]=(cardHelp||"hardware".equals(key)||singleSwitch(key))?ui.showInformation(t(title),body,closed,previewButton(key)):ui.show(t(title),body,closed);detail=opened[0];
    }
    private void supportedHardware(LinearLayout body){
        body.setTag("supported-hardware-content");
        int[][] sections={{R.string.hardware_platform_title,R.string.hardware_platform_body},{R.string.hardware_accord_title,R.string.hardware_accord_body},{R.string.hardware_civic_title,R.string.hardware_civic_body},{R.string.hardware_partial_title,R.string.hardware_partial_body},{R.string.hardware_unverified_title,R.string.hardware_unverified_body},{R.string.hardware_selection_title,R.string.hardware_selection_body}};
        for(int[] section:sections){ui.add(body,ui.text(t(section[0]),20,ui.text));TextView description=ui.text(t(section[1]),18,ui.muted);description.setTextIsSelectable(true);description.setLineSpacing(ui.dp(3),1);ui.add(body,description);}
    }
    private void androidTrackControls(LinearLayout body){
        ui.add(body,ui.text(t(R.string.settings_android_media),20,ui.text));
        toggle(body,"android-metadata-enabled",R.string.android_media_enabled,AndroidMediaSettings.enabled(this),R.string.android_media_notes,v->AndroidMediaSettings.enabled(this,v));
        TextView access=ui.text(t(AndroidMediaSettings.access(this)?R.string.android_media_access_on:R.string.android_media_access_off),17,ui.muted);ui.add(body,access);
        Button grant=ui.button(t(R.string.android_media_access),true,()->launch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));grant.setTag("android-metadata-access");ui.add(body,grant);
    }
    private CheckBox toggle(LinearLayout body,String tag,int title,boolean value,int help,DuduSettingsUi.Toggle action){
        ui.toggleRow(body,tag,t(title),value,help==0?null:t(help),on->{action.set(on);notifyOverlay();});return body.findViewWithTag(tag);
    }
    private void languageChoices(LinearLayout body){
        String[] modes={"system","ru","en"},labels={t(R.string.system_language),"Русский","English"};
        for(int i=0;i<modes.length;i++){final String mode=modes[i];ui.add(body,ui.choiceRow("settings-language-"+i,labels[i],mode.equals(I18n.language(this)),null,()->{I18n.language(this,mode);notifyOverlay();build();}));}
    }
    private void accentChoices(LinearLayout body){
        int[] names={R.string.accent_blue,R.string.accent_electric,R.string.accent_red,R.string.accent_teal,R.string.accent_green,R.string.accent_amber,R.string.accent_indigo};
        int current=ThemeSettings.accent(this);boolean custom=true;
        for(int i=0;i<AccentColors.PRESETS.length;i++){final int color=AccentColors.PRESETS[i];if(current==color)custom=false;ui.add(body,ui.choiceRow("settings-accent-"+i,t(names[i]),current==color,AccentColors.tone(color,ui.night),()->{ThemeSettings.accent(this,color);notifyOverlay();build();}));}
        ui.add(body,ui.choiceRow("settings-accent-custom",t(R.string.accent_custom),custom,current,()->new AccentController(this,this::build).showPicker()));ui.add(body,ui.heading(t(R.string.settings_help),t(R.string.accent_notes)));
    }
    private void stripControls(LinearLayout body){
        primary(body,"climate-strip","climate-strip-enabled",R.string.settings_compact_climate,R.string.settings_compact_climate_notes);
        CheckBox hide=toggle(body,"climate-strip-autohide",R.string.settings_strip_hide,ClimateStripOverlay.alwaysAutoHide(this),R.string.climate_strip_always_hide_notes,v->ClimateStripOverlay.alwaysAutoHide(this,v));hide.setEnabled(ClimateStripOverlay.enabled(this));
        CheckBox expand=toggle(body,"climate-strip-expand",R.string.settings_strip_buttons,ClimateStripOverlay.expandButton(this),R.string.climate_strip_button_notes,v->{ClimateStripOverlay.expandButton(this,v);build();});expand.setEnabled(ClimateStripOverlay.enabled(this));
        CheckBox buttonHide=toggle(body,"climate-strip-button-hide",R.string.settings_strip_buttons_hide,ClimateStripOverlay.buttonAutoHide(this),R.string.climate_strip_button_hide_notes,v->ClimateStripOverlay.buttonAutoHide(this,v));buttonHide.setEnabled(ClimateStripOverlay.enabled(this)&&ClimateStripOverlay.expandButton(this));
    }
    private void themeControls(LinearLayout body){
        ui.add(body,ui.heading(t(R.string.settings_theme_mode),t(R.string.theme_auto_criterion)));
        String[] modes={ThemeSettings.DAY,ThemeSettings.NIGHT,ThemeSettings.AUTO,ThemeSettings.SYSTEM};int selected=0;for(int i=0;i<modes.length;i++)if(modes[i].equals(ThemeSettings.mode(this)))selected=i;
        ui.add(body,ui.segments("settings-theme",new String[]{t(R.string.ui_day),t(R.string.ui_night),t(R.string.settings_solar),t(R.string.theme_system)},selected,i->{ThemeSettings.mode(this,modes[i]);notifyOverlay();build();}));
        if(ThemeSettings.AUTO.equals(ThemeSettings.mode(this))){ui.add(body,ui.heading(t(R.string.ui_theme_location),t(R.string.ui_enter_coordinates_or_obtain_them)));ui.add(body,ui.button(t(R.string.ui_location),false,()->themes.showLocation()));}
    }
    private void choiceList(LinearLayout body,String tag,String[] labels,int selected,DuduSettingsUi.Choice action){
        for(int i=0;i<labels.length;i++){final int index=i;ui.add(body,ui.choiceRow(tag+"-"+i,labels[i],selected==i,null,()->action.set(index)));}
    }
    private void auxName(LinearLayout body){
        ui.add(body,ui.heading(t(R.string.aux_name_title),t(R.string.aux_name_notes)));
        String[] values={"AUX","Android","Head Unit",t(R.string.aux_name_custom)};String current=SourceSettings.auxName(this);int selected=3;for(int i=0;i<3;i++)if(values[i].equals(current))selected=i;
        ui.add(body,ui.segments("aux-name",values,selected,i->{if(i<3){SourceSettings.auxName(this,values[i]);notifyOverlay();build();}else{showCustomName();}}));
        if(selected==3)ui.add(body,ui.button(current,false,this::showCustomName));
    }
    private void showCustomName(){
        LinearLayout box=ui.column();EditText input=ui.input(SourceSettings.auxCustomName(this),t(R.string.aux_name_custom));input.setTag("aux-custom-name-input");input.setContentDescription(t(R.string.aux_name_title));input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});ui.add(box,input);
        final Dialog[] name={null};ui.add(box,ui.button(t(R.string.ui_save),true,()->{SourceSettings.auxName(this,input.getText().toString());notifyOverlay();name[0].dismiss();build();}));name[0]=ui.show(t(R.string.aux_name_title),box,null);
    }
    private void background(LinearLayout body){
        toggle(body,"background-autostart",R.string.start_after_boot,BackgroundSettings.autoStart(this),R.string.keep_alive_help,v->BackgroundSettings.autoStart(this,v));
        toggle(body,"background-recovery",R.string.background_recovery,BackgroundRecovery.enabled(this),R.string.background_recovery_note,v->BackgroundRecovery.enabled(this,v));
        ui.add(body,ui.heading(t(R.string.settings_battery),t(R.string.keep_alive_help)));
        ui.add(body,ui.button(t(R.string.battery_settings),false,()->launch(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))));
        ui.add(body,ui.button(t(R.string.dudu_settings),false,()->launch(new Intent(Settings.ACTION_SETTINGS))));
    }
    private String previewExtra(String key){switch(key){case "climate-large":return "climateDemo";case "climate-strip":return "climateStripDemo";case "volume":return "demo";case "track":return "trackDemo";case "vehicle-menu":return "carMenuDemo";default:return null;}}
    private Button previewButton(String key){
        String extra=previewExtra(key);if(extra==null)return null;
        Button b=ui.button(t(R.string.settings_preview_overlay),false,()->{
            if(!Settings.canDrawOverlays(this)){Toast.makeText(this,t(R.string.ui_overlay_permission_not_granted),Toast.LENGTH_LONG).show();return;}
            if(!ProbeState.INSTANCE.overlaySnapshot().running){Toast.makeText(this,t(R.string.ui_connect_first),Toast.LENGTH_SHORT).show();return;}
            try{startService(new Intent(this,ProbeService.class).setAction(ProbeService.OVERLAY).putExtra(extra,true));}catch(RuntimeException e){Toast.makeText(this,t(R.string.settings_unavailable),Toast.LENGTH_LONG).show();}
        });b.setTag("settings-preview-"+extra);return b;
    }
    private void notifyOverlay(){if(ProbeState.INSTANCE.overlaySnapshot().running)try{startService(new Intent(this,ProbeService.class).setAction(ProbeService.OVERLAY));}catch(RuntimeException ignored){}}
    private void launch(Intent intent){try{startActivity(intent);}catch(RuntimeException e){Toast.makeText(this,t(R.string.settings_unavailable),Toast.LENGTH_LONG).show();}}
    private void removeText(ViewGroup parent,String text){for(int i=parent.getChildCount()-1;i>=0;i--){View v=parent.getChildAt(i);if(v instanceof TextView&&((TextView)v).getText().toString().equals(text))parent.removeViewAt(i);else if(v instanceof ViewGroup)removeText((ViewGroup)v,text);}}
    @Override protected void onResume(){super.onResume();resumed=true;build();themes.start();handler.removeCallbacks(refresh);handler.post(refresh);}
    @Override protected void onPause(){if(obd!=null)obd.close();super.onPause();}
    @Override protected void onStop(){resumed=false;handler.removeCallbacks(refresh);themes.stop();super.onStop();}
    @Override protected void onDestroy(){rebuilding=true;closeDetail();if(ui!=null)ui.close();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){super.onRequestPermissionsResult(code,permissions,grants);themes.permissionResult(code);if(code==747){VehicleDataAccess.get(this).refreshGps();build();}if(code==GPS_PERMISSION){boolean granted=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;getSharedPreferences("gps",0).edit().putBoolean("enabled",granted).apply();VehicleDataAccess.get(this).refreshGps();if(!granted)Toast.makeText(this,t(R.string.gps_permission),Toast.LENGTH_LONG).show();build();}if(code==ObdSettings.REQUEST&&obd!=null)obd.permissionResult();}
    void exportObdLog(){if(obdExport==null)obdExport=new JsonExport(this);obdExport.start();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(backup==null)backup=new BackupRestoreUi(this);backup.result(request,result,data);if(obdExport!=null)obdExport.result(request,result,data);}
}
