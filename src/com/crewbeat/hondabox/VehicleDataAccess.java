package com.crewbeat.hondabox;

import android.content.Context;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** The only Honda Box file that knows the concrete provider. Replace with a Binder client on extraction. */
public final class VehicleDataAccess {
    private static VehicleDataClient client;
    public static synchronized VehicleDataClient get(Context context) {
        if(client==null) {
            try {
                Class<?> provider=Class.forName("com.crewbeat.obd.android.AndroidObdClient");
                client=(VehicleDataClient)provider.getConstructor(Context.class).newInstance(context.getApplicationContext());
            } catch(ReflectiveOperationException|LinkageError unavailable) { client=new MissingProvider(); }
            client.setHistorySink(DriveLog.get(context));
        }
        Set<String> background=DashboardFields.read(context,"overview");
        MiniWidget.includeSensors(context,background);
        client.setDashboardFields(background,DashboardFields.read(context,"engine"));
        return client;
    }
    private VehicleDataAccess() {}
    private static final class MissingProvider implements VehicleDataClient {
        public VehicleProfile profile(){return new VehicleProfile("auto",0,0,0,0,"");}
        public void configureProfile(VehicleProfile profile){}
        public List<Calculated> calculated(){return Collections.emptyList();}
        public void resetLocalTrip(String trip){}
        public void setServiceActive(boolean active){}
        public FaultReport faults(){return new FaultReport(false,0,Collections.emptyList());}
        public void readFaults(){}
        public Snapshot snapshot(){return new Snapshot(Phase.UNAVAILABLE,Problem.BACKEND_MISSING,"","",Collections.emptyMap(),false,false,false);}
        public List<Device> pairedDevices(){return Collections.emptyList();}
        public void startDiscovery(){}
        public void stopDiscovery(){}
        public boolean discovering(){return false;}
        public String selectedDeviceId(){return "";}
        public void setEnhanced(boolean enabled){}
        public void connect(String id,boolean enhanced){}
        public void disconnect(){}
        public void setScreenActive(boolean active){}
        public void setAwake(boolean awake){}
        public void setEnginePage(boolean engine){}
        public void setReadMode(int mode){}
        public void setDemo(boolean demo){}
    }
}
