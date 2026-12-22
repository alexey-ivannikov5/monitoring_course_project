"""Integration test against a private, seeded lab. The same run may be replayed."""
import json, os, time
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

base=os.getenv('API_URL','http://localhost:8080')

def call(path, body=None, method=None, expect=200):
    req=Request(base+path,data=None if body is None else json.dumps(body).encode(),
                method=method,headers={'Content-Type':'application/json'})
    try:
        with urlopen(req, timeout=15) as response:
            result=json.load(response)
            status=response.status
    except HTTPError as e:
        status=e.code
        result=e.read().decode()
    print(req.get_method(),path,status, result if path not in ('/sensors','/incidents') else len(result))
    if status!=expect:
        raise RuntimeError(f'Expected {expect}, got {status}: {result}')
    return result

def point(value, at, sid=101):
    return {'sensorId':sid,'at':'2026-12-21T12:'+at+':00Z','value':value}

def run():
    assert len(call('/sensors'))>=7
    path='/configs/101'
    doc=call(path)
    assert doc['limits']['max']==35
    call(path,doc,'PUT')
    call(path,dict(doc,intervalSeconds=doc['intervalSeconds']+1),'PUT',409)
    def send(value, minute, expect=200, sid=101):
        return call('/readings',point(value,minute,sid),expect=expect)
    assert not send(35,'00')['reading']['triggered']
    first=send(38.5,'01')
    assert first['reading']['triggered']
    repeat=send(38.5,'01')
    assert repeat['repeated'] and repeat['newIncidentId'] is None
    send(40,'01',409)
    assert send(39,'02')['newIncidentId'] is None
    rows=call('/readings?sensorId=101&from=2026-12-21T12:00:00Z&to=2026-12-21T12:03:00Z')
    assert [r['value'] for r in rows]==[39,38.5,35]
    incidents=[r for r in call('/incidents') if r['sensor_id']==101
               and r['observed_at'].startswith('2026-12-21T12:01:00')]
    assert len(incidents)==1, incidents
    inc=incidents[0]
    assert inc['config_rev']==first['reading']['rev']
    close='/incidents/'+str(inc['id'])+'/resolve'
    payload={'at':'2026-12-21T12:05:00Z','operatorId':2}
    if not inc['resolved_at']:
        call(close,dict(payload,operatorId=1),expect=409)
        call(close,payload)
    call(close,payload,expect=409)
    assert send(39,'02')['newIncidentId'] is None
    send(25,'03',404,107)
    send(2,'03',400,103)
    assert send(1,'04',sid=103)['reading']['triggered']
    print('DEMO OK')

if __name__=='__main__':
    run()
