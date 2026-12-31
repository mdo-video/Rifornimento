import json
import unittest
from unittest.mock import patch
import migration

class CleanupTests(unittest.TestCase):
    def setUp(self):
        self.m=[{'id':i,'name':'Rifornimento-prova','size':20,'digest':'sha256:'+'a'*64} for i in range(1,10)]
        self.archive=[{'tag_name':f"legacy-ci-artifact-{e['id']}",'draft':False,'prerelease':True,'assets':[{'name':f"{e['name']}-{e['id']}.zip",'size':e['size'],'digest':e['digest'],'state':'uploaded'}]} for e in self.m]
        self.public={e['id']:dict(e,size_in_bytes=e['size']) for e in self.m}
        self.deleted=[]
        def gh(token,*args):
            if '--paginate' in args:return json.dumps([{'artifacts':list(self.public.values())+[{'id':999,'name':'github-pages'}]}])
            if 'DELETE' in args:
                i=int(args[-1].split('/')[-1]);self.public.pop(i);self.deleted.append(i);return ''
            raise AssertionError(args)
        def api(token,path):
            if '/releases/tags/' in path:return next(r for r in self.archive if path.endswith(r['tag_name']))
            return self.public[int(path.split('/')[-1])]
        for name,method in [('vis',lambda *a:None),('releases',lambda *a:self.archive),('api',api),('gh',gh)]:
            p=patch.object(migration,name,method);p.start();self.addCleanup(p.stop)
    def test_exact(self):
        migration.artifact_remove(self.m,'source','archive')
        self.assertEqual(self.deleted,list(range(1,10)))
    def test_archive_mismatch(self):
        self.archive[8]['assets'][0]['digest']='sha256:'+'b'*64
        with self.assertRaises(RuntimeError):migration.artifact_remove(self.m,'source','archive')
        self.assertEqual(self.deleted,[])
    def test_unknown_artifact_fail_closed(self):
        self.public[122]=dict(self.public[1],id=122)
        with self.assertRaises(RuntimeError):migration.artifact_remove(self.m,'source','archive')
        self.assertEqual(self.deleted,[])
    def test_idempotent(self):
        self.public.clear()
        migration.artifact_remove(self.m,'source','archive')
        self.assertEqual(self.deleted,[])
if __name__=='__main__':unittest.main()
