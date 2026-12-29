package com.crewbeat.vehicle.api;

import java.util.*;

/** Transport-neutral boundary. The provider owns wire commands/layouts; Debug exposes fixed tests and evidence. */
public interface VehicleDataClient {
    int API_VERSION=1;
    enum Phase { OFF, PAUSED, CONNECTING, DISCOVERING, LIVE, RETRYING, UNAVAILABLE }
    /** Monotonic timestamps captured when a live OBD connection ends. */
    final class ConnectionEnd {
        public final long at, gpsUpdatedAt;
        public final Reading speed;
        public ConnectionEnd(long at,long gpsUpdatedAt){this(at,gpsUpdatedAt,null);}
        public ConnectionEnd(long at,long gpsUpdatedAt,Reading speed){
            this.at=at;this.gpsUpdatedAt=gpsUpdatedAt;this.speed=speed;
        }
    }
    default ConnectionEnd connectionEnd(){return null;}
    /** One consistent view of This Trip and the live signals used by the end-of-trip overlay. */
    final class TripActivity {
        public final long tripId,lastGpsMotionAt;
        public final String adapter;
        public final boolean live,stopConfirmed;
        public final Reading rpm,speed,gps;
        public final ConnectionEnd disconnect;
        public TripActivity(long tripId,String adapter,boolean live,boolean stopConfirmed,Reading rpm,
                Reading speed,Reading gps,long lastGpsMotionAt,ConnectionEnd disconnect){
            this.tripId=tripId;this.adapter=adapter;this.live=live;this.stopConfirmed=stopConfirmed;
            this.rpm=rpm;this.speed=speed;this.gps=gps;this.lastGpsMotionAt=lastGpsMotionAt;
            this.disconnect=disconnect;
        }
    }
    /** Null for demo data and providers without trip tracking. */
    default TripActivity tripActivity(){return null;}
    enum Problem { NONE, PERMISSION, BLUETOOTH_OFF, NO_BLUETOOTH, CONNECTION, PROTOCOL, NO_ECU, DATA, BACKEND_MISSING, BLE_PROFILE, ADAPTER_RESPONSE }
    final class Device {
        public final String id, name, transport;
        /** Exclude missing names and address/hex placeholders from adapter discovery. */
        public static boolean hasUsableName(String name){
            if(name==null)return false;String value=name.trim();
            if(value.isEmpty()||value.equalsIgnoreCase("unknown")||value.equalsIgnoreCase("unknown device")||value.equalsIgnoreCase("unnamed")||value.equalsIgnoreCase("null"))return false;
            String hex=value.replaceFirst("(?i)^(?:ble:|classic:|0x)","").replaceAll("[:\\-\\s]","");
            return !hex.matches("(?i)[0-9a-f]{3,}");
        }
        public Device(String id, String name) { this(id,name,"Classic"); }
        public Device(String id,String name,String transport){this.id=id;this.name=name;this.transport=transport;}
    }
    final class Reading {
        public final String id, unit, source;
        public final String name, text;
        public final double value;
        public final long updatedAt, validFor;
        public final boolean experimental;
        public Reading(String id, double value, String unit, String source, long at, long ttl, boolean experimental) {
            this(id,id,value,"",unit,source,at,ttl,experimental);
        }
        public Reading(String id,String name,double value,String text,String unit,String source,long at,long ttl,boolean experimental){
            this.id=id;this.value=value;this.unit=unit;this.source=source;updatedAt=at;validFor=ttl;this.experimental=experimental;
            this.name=name;this.text=text;
        }
        public boolean fresh(long now) { return now>=updatedAt && now-updatedAt<=validFor; }
    }
    final class Sensor {
        public final String id,name,unit,source,request;
        public Sensor(String id,String name,String unit,String source){this(id,name,unit,source,"");}
        public Sensor(String id,String name,String unit,String source,String request){
            this.id=id;this.name=name;this.unit=unit;this.source=source;this.request=request;
        }
    }
    /** One failed polling cycle, including any slow-window retry, counts as one attempt. */
    enum PollError { NO_RESPONSE, INVALID_REPLY, BUFFER_FULL, CAN_ERROR, TIMEOUT, LINK_LOST }
    final class PollFailure {
        public static final int LIMIT=5;
        public final String request;
        public final int attempts;
        public final PollError error;
        public final long atMs;
        public PollFailure(String request,int attempts,PollError error,long atMs){
            this.request=request;this.attempts=attempts;this.error=error;this.atMs=atMs;
        }
        public boolean paused(){return attempts>=LIMIT;}
    }
    final class Snapshot {
        public final Phase phase;
        public final Problem problem;
        public final String deviceName, protocol;
        public final Map<String,Reading> readings;
        public final List<Sensor> sensors;
        public final Map<String,PollFailure> pollFailures;
        public PollFailure failureFor(String sensorId){
            if(pollFailures.isEmpty())return null;
            for(Sensor s:sensors)if(pollFailures.containsKey(s.request)
                    &&(s.id.equals(sensorId)||ReadingSources.canonical(s.id).equals(sensorId)))return pollFailures.get(s.request);
            return null;
        }
        public final boolean enabled, enhanced, demo;
        public Snapshot(Phase phase, Problem problem, String name, String protocol, Map<String,Reading> values, boolean enabled, boolean enhanced, boolean demo) {
            this(phase,problem,name,protocol,values,enabled,enhanced,demo,Collections.emptyList());
        }
        public Snapshot(Phase phase,Problem problem,String name,String protocol,Map<String,Reading> values,boolean enabled,boolean enhanced,boolean demo,List<Sensor> sensors){
            this(phase,problem,name,protocol,values,enabled,enhanced,demo,sensors,Collections.emptyMap());
        }
        public Snapshot(Phase phase,Problem problem,String name,String protocol,Map<String,Reading> values,boolean enabled,boolean enhanced,boolean demo,List<Sensor> sensors,Map<String,PollFailure> failures){
            this.pollFailures=failures.isEmpty()?Collections.emptyMap():Collections.unmodifiableMap(new LinkedHashMap<>(failures));
            this.phase=phase;this.problem=problem;deviceName=name;this.protocol=protocol;
            readings=Collections.unmodifiableMap(new LinkedHashMap<>(values));this.enabled=enabled;this.enhanced=enhanced;this.demo=demo;
            this.sensors=Collections.unmodifiableList(new ArrayList<>(sensors));
        }
    }
    enum FaultOutcome { OK, NO_RESPONSE, MALFORMED }
    final class FaultCode {
        public final String code, ecu, descriptionEn, descriptionRu;
        public FaultCode(String code,String ecu){this(code,ecu,"","");}
        public FaultCode(String code,String ecu,String en,String ru){this.code=code;this.ecu=ecu;descriptionEn=en;descriptionRu=ru;}
    }
    final class FaultGroup {
        public final String kind;public final FaultOutcome outcome;
        public final List<FaultCode> codes;public final Set<String> respondingEcus;
        public FaultGroup(String kind,FaultOutcome outcome,List<FaultCode> codes,Set<String> ecus){this.kind=kind;this.outcome=outcome;this.codes=Collections.unmodifiableList(new ArrayList<>(codes));respondingEcus=Collections.unmodifiableSet(new LinkedHashSet<>(ecus));}
    }
    final class FaultReport {
        public final boolean reading;public final long readAt;public final List<FaultGroup> groups;
        public FaultReport(boolean reading,long at,List<FaultGroup> groups){this.reading=reading;readAt=at;this.groups=Collections.unmodifiableList(new ArrayList<>(groups));}
    }
    final class DiagnosticEntry {
        public final long atMs;public final String kind,detail;
        public DiagnosticEntry(long at,String kind,String detail){atMs=at;this.kind=kind;this.detail=detail;}
    }
    final class Diagnostics {
        public final String stage,lastError;public final int connectionAttempts;
        public final List<DiagnosticEntry> entries;
        public Diagnostics(String stage,String error,int attempts,List<DiagnosticEntry> entries){this.stage=stage;lastError=error;connectionAttempts=attempts;this.entries=Collections.unmodifiableList(new ArrayList<>(entries));}
    }
    /** Bounded local connection/adapter trace; exporting is always a user action. */
    /** The host stores summaries only. Callbacks run on the provider thread unless noted. */
    interface HistorySink {
        default void begin(String transport, boolean wake) {}
        default void end(String reason) {}
        default void event(String kind, String detail) {}
        default void poll(long durationMs, boolean answered) {}
        default void problem(PollFailure failure) {}
        default void fuel(long now, long sampleAt, boolean running, double seconds,
                          double measuredSeconds, boolean baseline, boolean complete) {}
        /** Called off the UI thread. A clear operation requires a durable pre-clear snapshot. */
        default boolean scan(String kind, List<FaultGroup> groups, Double km, Map<String,Reading> readings) { return false; }
    }
    default void setHistorySink(HistorySink sink) {}
    /** Includes the unarchived current drive, taken under the same lock as the archive. */
    default List<TripRecord> monthlyTrips(){return tripHistory("CURRENT");}
    default Diagnostics diagnostics(){return new Diagnostics("","",0,Collections.emptyList());}
    /** Fixed, user-triggered diagnostic experiments. Never scheduled as normal sensors. */
    /** A single field from a validated CAN frame. Numeric values are in display units. */
    final class CanReading {
        public final int canId, samples;
        public final String lastFrame;
        public final double value, minimum, maximum;
        public CanReading(int canId,String hex,int samples,double value,double minimum,double maximum){
            this.canId=canId;lastFrame=hex;this.samples=samples;this.value=value;
            this.minimum=minimum;this.maximum=maximum;
        }
    }
    /** Adapter timings measured with the monotonic clock. Includes prompt handling. */
    final class CanTiming {
        public final long enterMs,monitorMs,restoreMs;
        public CanTiming(long enter,long monitor,long restore){
            enterMs=enter;monitorMs=monitor;restoreMs=restore;
        }
        public long totalMs(){return enterMs+monitorMs+restoreMs;}
    }
    /** Repeated payload byte. Only bits stable throughout the capture can be compared. */
    final class CanByte {
        public final int canId,position,value,mask;
        public CanByte(int id,int position,int value,int mask){
            this.canId=id;this.position=position;this.value=value;this.mask=mask;
        }
    }
    final class CanChange {
        public final int canId,position,from,to,mask;
        CanChange(CanByte a,CanByte b,int mask){
            canId=b.canId;position=b.position;from=a.value;to=b.value;this.mask=mask;
        }
    }
    /** An immutable point-in-time record. Wall-clock time is independent of the adapter's uptime. */
    final class CanCapture {
        public final long capturedAtMs;
        public final FuelResult monitor;
        public final CanTiming timing;
        public final int frames, identifiers;
        public final Map<String,CanReading> readings;
        public final String label;
        private final Map<Integer,CanByte> comparable;
        public CanCapture(long at,FuelResult monitor,int frames,int identifiers,Map<String,CanReading> readings,CanTiming timing){
            this(at,monitor,frames,identifiers,readings,timing,Collections.emptyList(),"");
        }
        public CanCapture(long at,FuelResult monitor,int frames,int identifiers,Map<String,CanReading> readings,
                          CanTiming timing,List<CanByte> bytes,String label){
            Map<Integer,CanByte> byPosition=new LinkedHashMap<>();
            for(CanByte b:bytes)byPosition.put((b.canId<<8)|b.position,b);
            comparable=Collections.unmodifiableMap(byPosition);
            this.label=label;
            this.timing=timing;
            capturedAtMs=at;this.monitor=monitor;this.frames=frames;this.identifiers=identifiers;
            this.readings=Collections.unmodifiableMap(new LinkedHashMap<>(readings));
        }
        public boolean canCompare(CanCapture previous,int... ids){
            if(previous==null||previous==this)return false;
            for(Map.Entry<Integer,CanByte> e:comparable.entrySet()){
                CanByte old=previous.comparable.get(e.getKey());
                if(old==null||(old.mask&e.getValue().mask)==0)continue;
                if(ids.length==0)return true;
                for(int id:ids)if(id==old.canId)return true;
            }
            return false;
        }
        public List<CanChange> changesSince(CanCapture previous){
            List<CanChange> diff=new ArrayList<>();
            if(previous!=null)for(Map.Entry<Integer,CanByte> e:comparable.entrySet()){
                CanByte old=previous.comparable.get(e.getKey()),now=e.getValue();
                if(old==null)continue;
                int bits=(old.value^now.value)&old.mask&now.mask;
                if(bits!=0)diff.add(new CanChange(old,now,bits));
            }
            return diff;
        }
    }
    default boolean canCaptureAvailable(){return false;}
    default boolean canCaptureRunning(){return false;}
    /** One passive read on the visible CAN page, on demand or by an explicitly selected interval. */
    default boolean requestCanCapture(){return false;}
    /** Optional diagnostic label for one manually requested snapshot. */
    default boolean requestCanCapture(String label){return requestCanCapture();}
    default void setCanScreenActive(boolean active){}
    /** Oldest first. Never mix devices, demo and real data. */
    default List<CanCapture> canCaptures(){return Collections.emptyList();}

    enum FuelTest { STANDARD, ENGINE_11, ENGINE_10, ENGINE_ALT_11, ENGINE_ALT_10,
        DIESEL_11, DIESEL_10, CLUSTER, RANGE, CONSUMPTION, PASSIVE_CAN, STANDARD_DA11,
        CU2_PRESSURE("1D","222203",10), CU2_GEAR("1D","222221",24),
        CU2_MIXTURE("11","222611",10), CU2_OIL("11","222666",12),
        CU2_ODOMETER("1D","222660",46), CU2_MISFIRES("1D","222663",42),
        CU2_VTC("11","222662",29), PASSIVE_CAN_11;

        /** A single explicit check. Monitor last so a lost stop prompt cannot cost us the ECU replies. */
        public static final List<FuelTest> QUICK_CHECK=Collections.unmodifiableList(
                Arrays.asList(ENGINE_11, ENGINE_ALT_11, PASSIVE_CAN_11));
        public boolean passive(){return this==PASSIVE_CAN || this==PASSIVE_CAN_11;}

        public final String target,command;
        public final int minimumBytes;
        FuelTest(){this("","",0);}
        FuelTest(String target,String command,int minimumBytes){
            this.target=target;this.command=command;this.minimumBytes=minimumBytes;
        }
        public boolean cu2(){return minimumBytes>0;}
    }
    enum FuelOutcome { RESPONSE, NO_DATA, NEGATIVE_RESPONSE, INVALID_RESPONSE, ADAPTER_UNSUPPORTED, ERROR, CANCELLED, CAPTURED }
    final class FuelValue {
        public final String id,unit;public final double value;
        public FuelValue(String id,double value,String unit){this.id=id;this.value=value;this.unit=unit;}
    }
    final class FuelResult {
        public final FuelTest test;public final FuelOutcome outcome;
        public final String request,ecu,raw,payload,detail;public final long atMs;
        public final boolean experimental,truncated;public final List<FuelValue> values;
        public FuelResult(FuelTest test,FuelOutcome outcome,String request,String ecu,String raw,String payload,String detail,long at,boolean truncated,List<FuelValue> values){
            this.test=test;this.outcome=outcome;this.request=request;this.ecu=ecu;this.raw=raw;this.payload=payload;this.detail=detail;atMs=at;this.truncated=truncated;experimental=test!=FuelTest.STANDARD&&test!=FuelTest.STANDARD_DA11;this.values=Collections.unmodifiableList(new ArrayList<>(values));
        }
    }
    final class FuelReport {
        public final boolean running;public final FuelTest active;public final int remaining;
        public final String deviceName;
        public final List<FuelResult> results, latestCheck, previousCheck;
        public FuelReport(boolean running,FuelTest active,int remaining,String deviceName,List<FuelResult> results){
            this(running,active,remaining,deviceName,results,Collections.emptyList(),Collections.emptyList());
        }
        public FuelReport(boolean running,FuelTest active,int remaining,String deviceName,Collection<FuelResult> results,
                          List<FuelResult> latestCheck,List<FuelResult> previousCheck){
            this.running=running;this.active=active;this.remaining=remaining;this.deviceName=deviceName;
            this.results=Collections.unmodifiableList(new ArrayList<>(results));
            this.latestCheck=Collections.unmodifiableList(new ArrayList<>(latestCheck));
            this.previousCheck=Collections.unmodifiableList(new ArrayList<>(previousCheck));
        }
    }
    /** One comparison only. Raw sender counts never substitute for a standard OBD reading. */
    final class FuelObservation {
        public final long elapsedMs;
        public final Integer k,level,sender,cluster;
        public final Double percent;
        public final String state;
        public FuelObservation(long at,Integer k,Integer level,Integer sender,Integer cluster,Double percent,String state){
            elapsedMs=at;this.k=k;this.level=level;this.sender=sender;this.cluster=cluster;
            this.percent=percent;this.state=state;
        }
        public String quality(){
            return "held".equals(state)||"projected".equals(state)?state:"experimental";
        }
        /** Tentative CU2 interpretation of 0x378. For comparison with the dashboard only. */
        public Integer rangeCandidateKm(){
            return cluster!=null&&cluster>0&&cluster<65535&&(cluster&31)==0?cluster/32:null;
        }
    }
    final class FuelSampling {
        public final boolean enabled,busy,paused,hasLog,writeFailed;
        public final FuelObservation current;
        public FuelSampling(boolean enabled,boolean busy,boolean paused,boolean hasLog,boolean writeFailed,FuelObservation current){
            this.enabled=enabled;this.busy=busy;this.paused=paused;this.hasLog=hasLog;
            this.writeFailed=writeFailed;this.current=current;
        }
    }
    default FuelSampling fuelSampling(){return new FuelSampling(false,false,false,false,false,null);}
    default boolean setFuelSampling(boolean enabled){return false;}
    /** Export worker only. Oldest record first, scoped to the selected device. */
    default String fuelSamplingLog(){return "[]";}
    enum FuelProfile { BASELINE, SLOW, AUTO, ELM_DEFAULT }
    default List<FuelResult> cu2Log(){return Collections.emptyList();}
    default boolean fuelTestsAvailable(){return false;}
    default FuelReport fuelReport(){return new FuelReport(false,null,0,"",Collections.emptyList());}
    /** Only the visible Debug fuel-test screen owns permission to enqueue an experiment. */
    default void setFuelTestScreenActive(boolean active){}
    /** Empty receiveFilter means all CAN IDs. Only PASSIVE_CAN accepts a filter. */
    default boolean runFuelTests(List<FuelTest> tests,String receiveFilter){return false;}
    /** Explicit comparison mode. Older providers only support BASELINE. */
    default boolean runFuelTests(List<FuelTest> tests,String receiveFilter,FuelProfile profile){return profile==FuelProfile.BASELINE&&runFuelTests(tests,receiveFilter);}
    default void cancelFuelTests(){}
    FaultReport faults();
    /** Explicit standard OBD stored/pending/permanent code read. */
    void readFaults();
    default boolean clearFaults(boolean extended){return false;}
    default String faultClearStatus(){return "";}
    final class VehicleProfile {
        public final String fuel,currency;public final double engineLitres,massKg,tankLitres,pricePerLitre;
        public VehicleProfile(String fuel,double engineLitres,double massKg,double tankLitres,double pricePerLitre,String currency){
            if(!Arrays.asList("auto","petrol","diesel").contains(fuel)||!Double.isFinite(engineLitres)||!Double.isFinite(massKg)||!Double.isFinite(tankLitres)||!Double.isFinite(pricePerLitre)||engineLitres<0||engineLitres>20||massKg<0||massKg>20000||tankLitres<0||tankLitres>1000||pricePerLitre<0||pricePerLitre>1000000)throw new IllegalArgumentException("vehicle profile");
            this.fuel=fuel;this.engineLitres=engineLitres;this.massKg=massKg;this.tankLitres=tankLitres;this.pricePerLitre=pricePerLitre;this.currency=currency==null?"":currency.trim();
        }
    }
    final class Calculated {
        public final String id,unit,quality,requires;public final Double value;public final long updatedAt;
        public Calculated(String id,Double value,String unit,String quality,String requires){this(id,value,unit,quality,requires,0);}
        public Calculated(String id,Double value,String unit,String quality,String requires,long at){this.id=id;this.value=value;this.unit=unit;this.quality=quality;this.requires=requires;updatedAt=at;}
    }
    VehicleProfile profile();
    void configureProfile(VehicleProfile profile);
    List<Calculated> calculated();
    void resetLocalTrip(String trip);
    final class TripRecord {
        public final double distance,fuel,seconds,moving,idle,fuelSeconds,fuelDistance,maxSpeed;public final Double consumption;public final long endedAt;public final String id;
        public TripRecord(double distance,double fuel,Double consumption){this(distance,fuel,consumption,0);}
        public TripRecord(double distance,double fuel,Double consumption,long endedAt){this.id="";this.distance=distance;this.fuel=fuel;this.consumption=consumption;this.endedAt=endedAt;seconds=moving=idle=fuelSeconds=fuelDistance=maxSpeed=Double.NaN;}
        public TripRecord(double[] data,long endedAt){this("",data,endedAt);}
        public TripRecord(String id,double[] data,long endedAt){this.id=id;if(data.length!=8)throw new IllegalArgumentException("trip record");distance=data[0];seconds=data[1];moving=data[2];idle=data[3];fuel=data[4];fuelSeconds=data[5];fuelDistance=data[6];maxSpeed=data[7];this.endedAt=endedAt;consumption=average(seconds,fuelSeconds,fuel,fuelDistance);}
        // Time is recorded in milliseconds. Compare integers to keep exactly 30% loss excluded.
        public static boolean hasCoverage(double seconds,double observed){
            return Double.isFinite(seconds)&&Double.isFinite(observed)&&seconds>0&&observed<=seconds+.001
                &&10.0*Math.round(observed*1000)>7.0*Math.round(seconds*1000);
        }
        public static Double average(double seconds,double observed,double litres,double matchedKm){
            if(!hasCoverage(seconds,observed)||!Double.isFinite(matchedKm)||matchedKm<=.1||!Double.isFinite(litres)||litres<0)return null;
            return litres/matchedKm*100;
        }
    }
    final class TrackPoint {
        public final long at;public final double latitude,longitude;public final boolean segment;public final String speedSource,fuelUnit;
        public final Double altitude,accuracy,speed,instantFuel,fuelRate,rpm,coolant,torque,estimatedTorque;
        public TrackPoint(long at,double latitude,double longitude,boolean segment,String source,String unit,Double[] data){this.at=at;this.latitude=latitude;this.longitude=longitude;this.segment=segment;speedSource=source;fuelUnit=unit;altitude=data[0];accuracy=data[1];speed=data[2];instantFuel=data[3];fuelRate=data[4];rpm=data[5];coolant=data[6];torque=data[7];estimatedTorque=data[8];}
    }
    default List<TrackPoint> tripTrack(String trip,String historyId){return java.util.Collections.emptyList();}
    default void clearTripTracks(String trip){}
    default List<TripRecord> tripHistory(String trip){return java.util.Collections.emptyList();}
    default void clearTripHistory(String trip){}
    /** Streaming equivalents for the full logical backup. No Android classes cross this boundary. */
    default void writeTripHistory(java.io.Writer writer)throws java.io.IOException{throw new UnsupportedOperationException();}
    default int readTripArchive(java.io.File file,boolean replace)throws java.io.IOException{throw new UnsupportedOperationException();}
    default String backupTripHistory(){throw new UnsupportedOperationException();}
    default int validateTripHistoryBackup(String json){throw new UnsupportedOperationException();}
    default void restoreTripHistory(String json){throw new UnsupportedOperationException();}

    default double calculatedTankCapacity(){return profile().tankLitres;}
    final class TankCalibration {
        public final double factor,lastActual,lastRaw;public final Double candidate;public final int samples;public final boolean active;public final String outcome;
        public final boolean complete;
        public TankCalibration(double factor,Double candidate,int samples,boolean active,String outcome,double lastActual,double lastRaw){
            this(factor,candidate,samples,active,outcome,lastActual,lastRaw,true);
        }
        public TankCalibration(double factor,Double candidate,int samples,boolean active,String outcome,double lastActual,double lastRaw,boolean complete){this.complete=complete;this.factor=factor;this.candidate=candidate;this.samples=samples;this.active=active;this.outcome=outcome;this.lastActual=lastActual;this.lastRaw=lastRaw;}
    }
    default TankCalibration tankCalibration(){return new TankCalibration(1,null,0,false,"RESET",0,0);}
    default void fillCalculatedTank(double litres,boolean completeHistory){throw new UnsupportedOperationException();}
    default void resetTankCalibration(){throw new UnsupportedOperationException();}
    default Double calculatedFuel(){return null;}
    default void setCalculatedFuel(double litres){throw new UnsupportedOperationException();}
    default void addCalculatedFuel(double litres){throw new UnsupportedOperationException();}
    default Double calculatedOdometer(){return null;}
    default void setCalculatedOdometer(double km){throw new UnsupportedOperationException();}
    Snapshot snapshot();
    List<Device> pairedDevices();
    void startDiscovery();
    void stopDiscovery();
    boolean discovering();
    String selectedDeviceId();
    void setEnhanced(boolean enabled);
    /** Only clears an existing pause for this adapter. Does not execute a command. */
    default boolean resumePolling(String deviceId,String request){return false;}
    void connect(String deviceId, boolean enhanced);
    void disconnect();
    /** Poll only while a data or connection UI is visible; leaving closes the connection. */
    void setScreenActive(boolean active);
    /** Existing Honda Box foreground service can keep recording while another screen is open. */
    void setServiceActive(boolean active);
    void setAwake(boolean awake);
    /** A radio-ready hint may unblock a pending connection. It must never power up or enable OBD. */
    default void onBluetoothReady(){}
    /** Only the head unit's explicit accessory power-off event, never a screen or app pause. */
    default void onAccessoryPowerOff(){setAwake(false);}
    void setEnginePage(boolean engine);
    /** 0 overview, 1 engine, 2 all sensors, 3 calculated inputs. */
    /** Selected dashboard IDs; calculation inputs remain mandatory. */
    default void refreshGps() {}
    default void setDashboardFields(java.util.Set<String> overview,java.util.Set<String> engine) {}

    void setReadMode(int mode);
    /** Explicit, clearly labelled simulation; never opens a Bluetooth connection. */
    void setDemo(boolean demo);
}
