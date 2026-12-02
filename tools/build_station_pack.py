#!/usr/bin/env python3
"""Build a licensed offline station pack from a complete Overpass JSON export."""
import argparse,json,sqlite3,datetime,pathlib,math
p=argparse.ArgumentParser();p.add_argument('source');p.add_argument('output');p.add_argument('--country',default='RU');a=p.parse_args()
data=json.loads(pathlib.Path(a.source).read_text());assert not data.get('remark'),'Incomplete Overpass export'
rows=[]
for item in data['elements']:
 pos=item.get('center',item);tags=item.get('tags',{});lat=pos.get('lat');lon=pos.get('lon')
 if lat is None or lon is None or not math.isfinite(lat) or not math.isfinite(lon) or abs(lat)>90 or abs(lon)>180:continue
 rows.append((a.country,item['type']+str(item['id']),tags.get('name',tags.get('brand','')),lat,lon))
assert rows
out=pathlib.Path(a.output);out.parent.mkdir(parents=True,exist_ok=True);temp=out.with_suffix('.tmp');temp.unlink(missing_ok=True)
db=sqlite3.connect(temp);db.executescript('CREATE TABLE stations(country TEXT NOT NULL,osm_id TEXT NOT NULL,name TEXT NOT NULL,lat REAL NOT NULL,lon REAL NOT NULL,PRIMARY KEY(country,osm_id)); CREATE INDEX station_location ON stations(lat,lon); CREATE TABLE packs(country TEXT PRIMARY KEY,updated INTEGER NOT NULL,count INTEGER NOT NULL); PRAGMA user_version=1;')
db.executemany('INSERT INTO stations VALUES(?,?,?,?,?)',rows)
source_date=data.get('osm3s',{}).get('timestamp_osm_base');date=datetime.datetime.fromisoformat(source_date.replace('Z','+00:00')) if source_date else datetime.datetime.now(datetime.timezone.utc)
db.execute('INSERT INTO packs VALUES(?,?,?)',(a.country,int(date.timestamp()*1000),len(rows)));db.commit();assert db.execute('PRAGMA integrity_check').fetchone()[0]=='ok';db.close();temp.replace(out)
print(len(rows),'records;',out.stat().st_size,'bytes; source',source_date)
