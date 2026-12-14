from pathlib import Path
import csv,re,sys

def check(root,release=False):
    docs=root/'docs'
    spec=(docs/'SPEC.md').read_text(encoding='utf-8-sig')
    reqs=re.findall(r'^## (R-\d+)\b',spec,re.M)
    errors=[]
    if len(set(reqs))!=len(reqs): errors.append('Duplicate requirement ID')
    with (docs/'tasks.csv').open(encoding='utf-8-sig',newline='') as f:
        reader=csv.DictReader(f)
        if reader.fieldnames!='task requirement owner state criterion result evidence'.split(): return ['Invalid columns']
        rows=list(reader)
    if not rows: errors.append('No tasks')
    seen=set()
    base=(docs/'evidence').resolve()
    for row in rows:
        if None in row or None in row.values():
            errors.append('Malformed row')
            continue
        t,r,o,s,c,v,e=[x.strip() for x in row.values()]
        def fail(msg): errors.append(t+' '+msg)
        if t in seen or not re.fullmatch(r'T-\d+',t): fail('duplicate or invalid ID')
        seen.add(t)
        if r not in reqs: fail('unknown requirement')
        if s not in ('planned','active','blocked','pending','done'): fail('invalid state')
        if v not in ('pass','fail','blocked','unrun'): fail('invalid result')
        if s!='planned' and (not c or o.lower() in ('','unassigned')): fail('missing owner or criterion')
        if s=='done' and v!='pass': fail('unverified completion')
        if release and s!='done': fail('still open')
        if e or v in ('pass','fail'):
            path=(base/e).resolve()
            if not path.is_relative_to(base) or not path.is_file() or path.name.lower()=='readme.md' or not path.read_bytes().strip():
                fail('missing or invalid evidence')
    if release:
        for req in set(reqs)-{x.get('requirement') for x in rows}: errors.append(req+' has no task')
    return errors

if __name__=='__main__':
    errors=check(Path(__file__).resolve().parents[1],'--release' in sys.argv)
    print('\n'.join(errors) if errors else 'Record checks passed')
    sys.exit(int(bool(errors)))
