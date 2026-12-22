"""Activate a newly registered temperature sensor only after writing its CouchDB settings."""
import os,psycopg2
from init import request
with psycopg2.connect(os.getenv('LAB_DSN','postgresql://monitor:local-demo-only@postgres/monitoring')) as db:
    with db.cursor() as c:
        c.execute("SELECT id FROM sensors WHERE serial_number='T-004' FOR UPDATE")
        sid=c.fetchone()[0]
        key=f'sensor:{sid}'
        path='/configs/'+key
        if request(path,allowed=(404,)) is None:
            request(path,{'_id':key,'type':'temperature','intervalSeconds':10,'limits':{'max':35}})
        if request(path)['type']!='temperature':
            raise ValueError('Check existing configuration')
        c.execute("UPDATE sensors SET active=true WHERE id=%s",(sid,))
        print(key,'active')
