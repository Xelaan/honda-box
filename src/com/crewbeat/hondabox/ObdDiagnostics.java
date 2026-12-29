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
        VehicleDataClient.FuelReport fuel=client.fuelReport();
        // Device capability only. Do not enumerate USB devices or ask for USB access.
        out.put("usbHostDeclared",context.getPackageManager().hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_USB_HOST));
        out.put("accordCU2Tests",probeResults(client.cu2Log()));
        out.put("canSnapshots",s.demo?new JSONArray():canSnapshots(client.canCaptures()));
        VehicleDataClient.FuelSampling sampling=client.fuelSampling();
        out.put("fuelSampling",new JSONObject().put("version",1).put("enabled",sampling.enabled)
                .put("paused",sampling.paused).put("writeFailed",sampling.writeFailed)
                .put("samples",new JSONArray(client.fuelSamplingLog())));
        out.put("fuelTests",new JSONObject().put("device",fuel.deviceName).put("running",fuel.running)
                .put("active",fuel.active==null?JSONObject.NULL:fuel.active.name()).put("remaining",fuel.remaining)
                .put("results",probeResults(fuel.results)).put("latestCheck",probeResults(fuel.latestCheck))
                .put("previousCheck",probeResults(fuel.previousCheck)));
        JSONArray readings=new JSONArray();for(VehicleDataClient.Reading r:s.readings.values())readings.put(new JSONObject().put("id",r.id).put("name",r.name).put("value",Double.isFinite(r.value)?r.value:JSONObject.NULL).put("text",r.text).put("unit",r.unit).put("source",r.source).put("ageMs",Math.max(0,now-r.updatedAt)).put("experimental",r.experimental));out.put("lastReadings",readings);
        JSONArray sensors=new JSONArray();
        for(VehicleDataClient.Sensor sensor:s.sensors)sensors.put(new JSONObject().put("id",sensor.id)
                .put("name",sensor.name).put("unit",sensor.unit).put("source",sensor.source).put("request",sensor.request));
        out.put("sensorCatalogue",sensors);
        JSONArray failures=new JSONArray();
        for(VehicleDataClient.PollFailure failure:s.pollFailures.values()){
            JSONArray affected=new JSONArray();
            for(VehicleDataClient.Sensor sensor:s.sensors)if(sensor.request.equals(failure.request))affected.put(sensor.id);
            failures.put(new JSONObject().put("request",failure.request).put("attempts",failure.attempts)
                    .put("limit",VehicleDataClient.PollFailure.LIMIT).put("error",failure.error.name())
                    .put("atMs",failure.atMs).put("paused",failure.paused()).put("sensors",affected));
        }
        out.put("pollFailures",failures);
        JSONArray groups=new JSONArray();VehicleDataClient.FaultReport report=client.faults();for(VehicleDataClient.FaultGroup group:report.groups){JSONArray codes=new JSONArray();for(VehicleDataClient.FaultCode code:group.codes)codes.put(new JSONObject().put("code",code.code).put("ecu",code.ecu).put("descriptionEn",code.descriptionEn).put("descriptionRu",code.descriptionRu));groups.put(new JSONObject().put("kind",group.kind).put("outcome",group.outcome.name()).put("codes",codes));}out.put("faults",groups).put("faultReadAgeMs",report.readAt==0?JSONObject.NULL:Math.max(0,now-report.readAt));
        return out;
    }
    private ObdDiagnostics(){}
    static JSONArray canSnapshots(java.util.List<VehicleDataClient.CanCapture> snapshots)throws JSONException{
        JSONArray captures=new JSONArray();
        VehicleDataClient.CanCapture previous=null;
        for(VehicleDataClient.CanCapture capture:snapshots){
            if("DEMO".equals(capture.monitor.ecu))continue;
            JSONObject fields=new JSONObject();
            for(java.util.Map.Entry<String,VehicleDataClient.CanReading> entry:capture.readings.entrySet()){
                VehicleDataClient.CanReading reading=entry.getValue();
                fields.put(entry.getKey(),new JSONObject().put("id",Integer.toHexString(reading.canId).toUpperCase(java.util.Locale.US))
                        .put("value",reading.value).put("samples",reading.samples)
                        .put("min",reading.minimum).put("max",reading.maximum).put("lastFrame",reading.lastFrame));
            }
            JSONObject item=probeResult(capture.monitor).put("capturedAtMs",capture.capturedAtMs)
                    .put("frames",capture.frames).put("identifiers",capture.identifiers).put("fields",fields);
            VehicleDataClient.CanTiming timing=capture.timing;
            if(timing!=null)item.put("timingMs",new JSONObject().put("enter",timing.enterMs)
                    .put("monitor",timing.monitorMs).put("restore",timing.restoreMs).put("total",timing.totalMs()));
            if(!capture.label.isEmpty())item.put("comparisonTest",capture.label);
            if(capture.canCompare(previous)){
                JSONArray changes=new JSONArray();
                for(VehicleDataClient.CanChange change:capture.changesSince(previous)){
                    changes.put(new JSONObject().put("id",String.format(java.util.Locale.ROOT,"%03X",change.canId))
                            .put("byte",change.position).put("from",change.from).put("to",change.to)
                            .put("changedMask",change.mask));
                }
                item.put("comparedToMs",previous.capturedAtMs).put("stableChanges",changes);
            }
            previous=capture;
            captures.put(item);
        }
        return captures;
    }
    private static JSONArray probeResults(java.util.List<VehicleDataClient.FuelResult> results)throws JSONException{
        JSONArray array=new JSONArray();
        for(VehicleDataClient.FuelResult result:results)array.put(probeResult(result));
        return array;
    }
    private static JSONObject probeResult(VehicleDataClient.FuelResult r)throws JSONException{
        JSONArray candidates=new JSONArray();
        for(VehicleDataClient.FuelValue v:r.values)
            candidates.put(new JSONObject().put("id",v.id).put("value",v.value).put("unit",v.unit));
        JSONObject result=new JSONObject().put("test",r.test.name()).put("outcome",r.outcome.name())
                .put("request",r.request).put("ecu",r.ecu).put("raw",r.raw).put("payload",r.payload)
                .put("detail",r.detail).put("atMs",r.atMs).put("experimental",r.experimental)
                .put("truncated",r.truncated).put("candidateValues",candidates);
        if(r.test.cu2())result.put("txCanId","18DA"+r.test.target+"F1").put("rxCanId","18DAF1"+r.test.target);
        else if(r.test==VehicleDataClient.FuelTest.ENGINE_11||r.test==VehicleDataClient.FuelTest.ENGINE_ALT_11)
            result.put("txCanId","18DA11F1").put("rxCanId","18DAF111");
        else if(r.test==VehicleDataClient.FuelTest.PASSIVE_CAN_11)result.put("monitorProtocol",6);
        return result;
    }
}
