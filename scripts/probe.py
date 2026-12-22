"""Use a fresh experiment ID for each outage. Never retry at a weaker consistency level."""
from cassandra.cluster import Cluster
from cassandra import ConsistencyLevel as CL, Unavailable
from cassandra.query import SimpleStatement
from cassandra.policies import FallthroughRetryPolicy
from time import perf_counter
import sys,os,datetime

phase, run = sys.argv[1:]
assert phase in ('before','down','after')
with Cluster([os.getenv('CASS_HOST','cass1')],protocol_version=4) as cluster:
    s=cluster.connect('monitoring')
    print(phase, run, datetime.datetime.now(datetime.timezone.utc).isoformat())
    print('replicas:',sorted(h.address for h in cluster.metadata.get_replicas('monitoring',run.encode())))
    if phase=='before':
        s.execute(SimpleStatement("INSERT INTO probes (experiment,payload) VALUES (%s,'initial')",
                                 consistency_level=CL.ALL),[run])
    def probe(op, level, query, values):
        start=perf_counter()
        try:
            result=s.execute(SimpleStatement(query,consistency_level=level,retry_policy=FallthroughRetryPolicy()),values,
                             trace=phase=='before' and op=='read' and level==CL.QUORUM)
            row=result.one()
            ok=True
        except Unavailable as e:
            row=str(e)
            ok=False
        print(op, CL.value_to_name[level], 'OK' if ok else 'UNAVAILABLE',round((perf_counter()-start)*1000,2),'ms',row)
        assert ok == (phase!='down' or level!=CL.ALL)
        if ok and op=='read': assert row and row.payload=='initial'
        if ok and phase=='before' and op=='read' and level==CL.QUORUM:
            trace=result.get_query_trace()
            print('trace:',trace.trace_id)
            for event in trace.events[:18]: print(event.source,event.description)
    for level in (CL.ONE,CL.QUORUM,CL.ALL):
        probe('read', level, 'SELECT payload FROM probes WHERE experiment=%s',[run])
        probe('write',level,'INSERT INTO probes (experiment,payload) VALUES (%s,%s)',
              [run+'-'+phase+'-'+str(level),phase])
    if phase=='after':
        row=s.execute(SimpleStatement('SELECT payload FROM probes WHERE experiment=%s',
                                      consistency_level=CL.ALL),[run+'-down-'+str(CL.QUORUM)]).one()
        assert row and row.payload=='down'
        print('ALL read of QUORUM write made during outage:',row)
