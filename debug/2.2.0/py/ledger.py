import json,time
class Ledger:
    def __init__(self,path,sid):
        self.path=path
        self.sid=sid
        try:
            data=json.loads(path.read_text())
            self.rows=[row for row in data if isinstance(row,list) and len(row)==6 and all(type(v)==int for v in row)][-30:]
        except (OSError,ValueError,TypeError):self.rows=[]
        self.done=False
    def finish(self,outcome,level,heart,floor,count):
        if self.done or outcome not in ('VICTORY','DEATH'):return
        self.done=True
        self.rows=(self.rows+[[int(time.time()),int(outcome=='VICTORY'),int(level),int(heart),int(floor or 0),int(count)]])[-30:]
        try:
            tmp=self.path.with_suffix(".tmp")
            tmp.write_text(json.dumps(self.rows))
            tmp.replace(self.path)
        except OSError:pass
