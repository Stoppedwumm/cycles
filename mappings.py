import re
lines=open('client.txt').read().splitlines()
C={a:b for a,b in re.findall(r'^(\S+) -> (\S+):$', '\n'.join(lines),re.M)}
def d(t):
 if t.endswith('[]'):return '['+d(t[:-2])
 return dict(zip('void boolean byte char short int long float double'.split(),'VZBCSIJFD')).get(t,'L'+C.get(t,t).replace('.','/')+';')
print('tiny\t2\t0\tofficial\tnamed')
for l in lines:
 if l.startswith('#'):continue
 if not l.startswith(' '):
  a,b=l[:-1].split(' -> ');print('c',b.replace('.','/'),a.replace('.','/'),sep='\t');continue
 a,b=re.sub(r'^\s*(\d+:\d+:)?','',l).split(' -> ')
 t,n=a.split()
 if '(' in n:
  n,args=n.split('(');desc='('+''.join(d(x) for x in args[:-1].split(',') if x)+')'+d(t);k='m'
 else:k='f';desc=d(t)
 print('',k,desc,b,n,sep='\t')
