"""One injected transaction error, only on the private course stand, after demo.py."""
import os,copy
import psycopg2
from demo import call,point

db=psycopg2.connect(os.getenv('LAB_DSN','postgresql://monitor:local-demo-only@postgres/monitoring'))
db.autocommit=True
path='/configs/102'
original=call(path)
assert original['limits']['min']==20
sample=point(17,'10',102)
with db.cursor() as c:
    c.execute("SELECT max(observed_at) FROM incidents WHERE sensor_id=102")
    last=c.fetchone()[0]
    if last and last.isoformat()[:10]>='2026-12-21':
        print('Already tested. Run on a fresh stand for a new fault injection.')
        raise SystemExit(0)
    # This trigger is restricted to the synthetic event. Other measurements are unaffected.
    c.execute("""
    CREATE FUNCTION fail_demo_102() RETURNS trigger LANGUAGE plpgsql AS $$
    BEGIN RAISE EXCEPTION 'Intentional demo failure'; END $$;
    CREATE TRIGGER fail_demo_102 BEFORE INSERT ON incidents FOR EACH ROW
      WHEN (NEW.sensor_id=102 AND NEW.observed_at='2026-12-21 12:10:00Z'::timestamptz)
      EXECUTE FUNCTION fail_demo_102();
    """)
    try:
        call('/readings',sample,expect=503)
        rows=call('/readings?sensorId=102&from=2026-12-21T12:10:00Z&to=2026-12-21T12:11:00Z')
        assert len(rows)==1 and rows[0]['threshold']==20
        c.execute('SELECT count(*) FROM incidents WHERE sensor_id=102 AND resolved_at IS NULL')
        assert c.fetchone()[0]==0
    finally:
        c.execute('DROP TRIGGER fail_demo_102 ON incidents; DROP FUNCTION fail_demo_102()')
    new=copy.deepcopy(original)
    new['limits']['min']=15
    response=call(path,new,'PUT')
    try:
        receipt=call('/readings',sample)
        assert receipt['repeated'] and receipt['newIncidentId'] is not None
        c.execute('SELECT threshold, config_rev FROM incidents WHERE id=%s',(receipt['newIncidentId'],))
        assert c.fetchone()==(20,rows[0]['rev'])
        assert call('/readings',sample)['newIncidentId'] is None
        print('RECOVERY OK, threshold 20, one incident')
    finally:
        original['_rev']=response['rev']
        call(path,original,'PUT')
db.close()
