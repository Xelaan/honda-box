package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import com.crewbeat.vehicle.api.VehicleDataClient;import java.io.*;import java.nio.charset.StandardCharsets;
final class BackupRestoreUi {
 private static final int SAVE=741,LOAD=742;private final Activity activity;private final VehicleDataClient client;private final Handler handler=new Handler(Looper.getMainLooper());private boolean busy;private DuduSettingsUi ui;
 BackupRestoreUi(Activity a){activity=a;client=VehicleDataAccess.get(a);}private boolean ru(){return I18n.language(activity).equals("ru");}private void toast(String text){Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
 void show(DuduSettingsUi style){ui=style;LinearLayout body=ui.column();ui.add(body,ui.text(ru()?"Настройки, конфигурация климата, ТО, расчётные параметры, итоги поездок и вся история. Формат резервной копии: 1. Демо-история, журналы и разрешения Android не включаются.":"Settings, climate configuration, service records, calculation parameters, trip totals and full history. Backup format: 1. Demo history, logs and Android permissions are excluded.",19,ui.muted));ui.add(body,ui.button(ru()?"Сохранить копию":"Back up",true,()->pick(SAVE)));ui.add(body,ui.button(ru()?"Восстановить из файла":"Restore from file",false,()->pick(LOAD)));ui.showInformation(ru()?"Резервная копия":"Backup and restore",body,null);}
 private void pick(int code){if(busy)return;try{Intent intent=new Intent(code==SAVE?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");if(code==SAVE)intent.putExtra(Intent.EXTRA_TITLE,"Honda-Box-backup-"+System.currentTimeMillis()+".json");activity.startActivityForResult(intent,code);}catch(ActivityNotFoundException e){toast(ru()?"Выбор файлов недоступен":"File picker unavailable");}}
 void result(int request,int result,Intent data){
  if((request!=SAVE&&request!=LOAD)||result!=Activity.RESULT_OK||data==null||data.getData()==null||busy)return;
  busy=true;
  toast(request==SAVE?(ru()?"Проверка резервной копии…":"Verifying backup…"):(ru()?"Чтение резервной копии…":"Reading backup…"));
  new Thread(()->{
   File file=null;
   try{
    file=File.createTempFile("honda-backup-", ".json",activity.getCacheDir());
    AppDataBackup backup=new AppDataBackup(activity,client);
    if(request==SAVE){
     backup.saveVerified(file);
     try(InputStream in=new FileInputStream(file);
         OutputStream out=activity.getContentResolver().openOutputStream(data.getData(),"wt")){
      if(out==null)throw new IOException("Cannot open file");
      AppDataBackup.transfer(in,out);
     }
     handler.post(()->{busy=false;toast(ru()?"Резервная копия сохранена":"Backup saved");});
    }else{
     try(InputStream in=activity.getContentResolver().openInputStream(data.getData());
         OutputStream out=new FileOutputStream(file)){
      if(in==null)throw new IOException("Cannot open file");
      AppDataBackup.transfer(in,out);
     }
     int count=backup.inspect(file);
     File ready=file;
     handler.post(()->confirm(ready,count));
     file=null; // Dialog owns this staging file.
    }
   }catch(Exception e){
    handler.post(()->{busy=false;toast((ru()?"Ошибка резервной копии. ":"Backup error. ")+e.getMessage());});
   }finally{if(file!=null)file.delete();}
  },"HondaBackup").start();
 }
 private void confirm(File file,int count){
  busy=false;
  if(activity.isFinishing()||activity.isDestroyed()){file.delete();return;}
  if(ui==null)ui=new DuduSettingsUi(activity);
  final Dialog[] dialog={null};
  final boolean[] accepted={false};
  Button confirm=ui.button(ru()?"Заменить данные":"Replace data",true,()->{
   if(busy)return;
   accepted[0]=true;dialog[0].dismiss();restore(file);
  });
  dialog[0]=ui.showInformation(ru()?"Восстановить копию?":"Restore backup?",
      ui.text((ru()?"Поездок в архиве — ":"Saved trips · ")+count+"\n\n"+
          (ru()?"Настройки, ТО, итоги поездок и история будут заменены. После восстановления откройте приложение снова.":
          "This replaces all settings, maintenance records, trip totals and history. Reopen Honda Box after restoration."),20,ui.text),
      ()->{if(!accepted[0])file.delete();},confirm);
 }
 private void restore(File file){
  busy=true;client.disconnect();
  new Thread(()->{
   try{
    new AppDataBackup(activity,client).restoreFile(file);
    handler.post(()->{
     toast(ru()?"Данные восстановлены. Откройте Honda Box снова.":"Data restored. Reopen Honda Box.");
     activity.finishAffinity();handler.postDelayed(()->android.os.Process.killProcess(android.os.Process.myPid()),700);
    });
   }catch(Exception e){
    handler.post(()->{busy=false;toast((ru()?"Ошибка восстановления. ":"Restore failed. ")+e.getMessage());});
   }finally{file.delete();}
  },"HondaRestore").start();
 }
}
