"""Initialise only the isolated demonstration clusters. Existing configurations survive restarts."""
from pathlib import Path
import argparse, base64, json, os, time
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

root = Path(__file__).resolve().parents[1]
url = os.getenv('COUCH_URL','http://couch1.local:5984')
nodes = os.getenv('COUCH_NODES',','.join(f'couchdb@couch{i}.local' for i in range(1,4))).split(',')

def request(path, data=None, allowed=()):
    credentials = f"{os.environ['COUCHDB_USER']}:{os.environ['COUCHDB_PASSWORD']}"
    auth = base64.b64encode(credentials.encode()).decode()
    body = None if data is None else json.dumps(data).encode()
    req = Request(url+path, data=body, method='PUT' if body is not None else 'GET', headers={'Authorization':'Basic '+auth,'Content-Type':'application/json'})
    try:
        with urlopen(req, timeout=10) as r:
            return json.load(r)
    except HTTPError as e:
        if e.code not in allowed:
            print(e.read().decode())
            raise
        return None

def couch():
    for _ in range(60):
        try:
            current = request('/_membership')
            break
        except URLError:
            time.sleep(2)
    else:
        raise RuntimeError('CouchDB unavailable')
    for name in nodes:
        if name not in current['all_nodes']:
            request('/_node/_local/_nodes/'+name, {})
    for _ in range(90):
        state = request('/_membership')
        if set(state['cluster_nodes']) == set(state['all_nodes']) == set(nodes):
            break
        time.sleep(1)
    else:
        raise RuntimeError(state)
    print(state)
    for name in ['_users','_replicator','_global_changes','configs']:
        request('/'+name+'?q=4&n=3',{},(412,))
    for doc in json.loads((root/'couchdb/configs.json').read_text()):
        path='/configs/'+doc['_id']
        if request(path,allowed=(404,)) is None:
            request(path,doc)
    print(request('/configs')['cluster'])
    print(request('/configs/_shards'))
    print(request('/configs/_shards/sensor:101'))
    print('configs:',request('/configs/_all_docs')['total_rows'])

def cassandra():
    from cassandra.cluster import Cluster
    with Cluster([os.getenv('CASS_HOST','cass1')],protocol_version=4) as cluster:
        session=cluster.connect()
        for query in (root/'cassandra/schema.cql').read_text().split(';'):
            if query.strip():
                session.execute(query)
        print([(h.address,h.datacenter,h.is_up) for h in cluster.metadata.all_hosts()])

if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('database', nargs='?', choices=['all', 'couch', 'cassandra'], default='all')
    database = parser.parse_args().database
    if database in ('all', 'couch'):
        couch()
    if database in ('all', 'cassandra'):
        cassandra()
