package com.crewbeat.hondabox;

import android.content.Context;
import android.os.SystemClock;
import com.crewbeat.vehicle.api.VehicleDataClient;
import org.json.*;

/** Public wrapper serializes a user-requested report without depending on the optional provider. */
final class ObdDiagnostics {
    static JSONObject export(Context context)throws JSONException{
        VehicleDataClient client=VehicleDataAccess.get(context);VehicleDataClient.Snapshot s=client.snapshot();VehicleDataClient.Diagnostics d=client.diagnostics();long now=SystemClock.elapsedRealtime();
        JSONObject out=new JSONObject().put("phase",s.phase.name()).put("problem",s.problem.name()).put("device",s.deviceName).put("transport",client.selectedDeviceId().startsWith("ble:")?"BLE":"Classic").put("protocol",s.protocol).put("enhanced",s.enhanced).put("demo",s.demo).put("stage",d.stage).put("lastError",d.lastError).put("connectionAttempts",d.connectionAttempts);
        JSONArray trace=new JSONArray();for(VehicleDataClient.DiagnosticEntry e:d.entries)trace.put(new JSONObject().put("atMs",e.atMs).put("kind",e.kind).put("detail",e.detail));out.put("trace",trace);
        JSONArray readings=new JSONArray();for(VehicleDataClient.Reading r:s.readings.values())readings.put(new JSONObject().put("id",r.id).put("name",r.name).put("value",Double.isFinite(r.value)?r.value:JSONObject.NULL).put("text",r.text).put("unit",r.unit).put("source",r.source).put("ageMs",Math.max(0,now-r.updatedAt)).put("experimental",r.experimental));out.put("lastReadings",readings);
        JSONArray sensors=new JSONArray();for(VehicleDataClient.Sensor sensor:s.sensors)sensors.put(new JSONObject().put("id",sensor.id).put("name",sensor.name).put("unit",sensor.unit).put("source",sensor.source));out.put("sensorCatalogue",sensors);
        JSONArray groups=new JSONArray();VehicleDataClient.FaultReport report=client.faults();for(VehicleDataClient.FaultGroup group:report.groups){JSONArray codes=new JSONArray();for(VehicleDataClient.FaultCode code:group.codes)codes.put(new JSONObject().put("code",code.code).put("ecu",code.ecu).put("descriptionEn",code.descriptionEn).put("descriptionRu",code.descriptionRu));groups.put(new JSONObject().put("kind",group.kind).put("outcome",group.outcome.name()).put("codes",codes));}out.put("faults",groups).put("faultReadAgeMs",report.readAt==0?JSONObject.NULL:Math.max(0,now-report.readAt));
        return out;
    }
    private ObdDiagnostics(){}
}
