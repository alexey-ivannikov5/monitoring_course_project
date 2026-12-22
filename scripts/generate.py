"""Generate safe temperature readings across midnight, replaying the same input on transient errors."""
from datetime import datetime, timedelta, timezone
from urllib.error import URLError
from demo import call
import time,sys
count=int(sys.argv[1]) if len(sys.argv)>1 else 30
assert 1<=count<=1000
start=datetime(2026,12,22,23,59,tzinfo=timezone.utc)
interval=call('/configs/101')['intervalSeconds']
for i in range(count):
    event={'sensorId':101,'at':(start+timedelta(seconds=i*interval)).isoformat(),'value':22+(i*7%25)/10}
    for attempt in range(4):
        try:
            call('/readings',event)
            break
        except (URLError,TimeoutError,RuntimeError) as err:
            if attempt==3 or (isinstance(err,RuntimeError) and 'got 503' not in str(err)):
                raise
            time.sleep(2**attempt)
rows=call('/readings?sensorId=101&from=2026-12-22T23:59:00Z&to='+
          (start+timedelta(seconds=interval*count)).strftime('%Y-%m-%dT%H:%M:%SZ'))
assert len(rows)==count
assert rows[0]['value']==event['value']
print('GENERATOR OK',len(rows))
