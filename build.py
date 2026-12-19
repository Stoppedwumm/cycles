"""Reproducible Java 21 build. Only the mod classes and metadata ship."""
from pathlib import Path
import json,os,zipfile,hashlib,subprocess,sys,shutil,re
root=Path(__file__).resolve().parent
cache=root/'.build'
cache.mkdir(exist_ok=True)
os.chdir(cache)
def run(*cmd,**kwargs):
    subprocess.run(cmd,check=True,**kwargs)
for name,(url,digest) in json.loads((root/'dependencies.json').read_text()).items():
    if not Path(name).exists():
        run('curl','-fLsS','--retry','3',url,'-o',name)
    if hashlib.sha256(Path(name).read_bytes()).hexdigest()!=digest:
        sys.exit('Checksum mismatch for '+name+'; remove the cached file and retry.')
with zipfile.ZipFile('server') as z:
    libs=[f for f in z.namelist() if f.startswith('META-INF/libraries/') and f.endswith('.jar')]
    for f in libs: z.extract(f)
    server=z.extract('META-INF/versions/1.21.11/server-1.21.11.jar')
with zipfile.ZipFile('inter.jar') as z:
    Path('inter.tiny').write_bytes(z.read('mappings/mappings.tiny'))
with open('cn.tiny','w') as f:run(sys.executable,root/'mappings.py',stdout=f)
def remap(src,dest,mapping,a,b,*args):
    Path(dest).unlink(missing_ok=True)
    run('java','-Xmx1500m','-jar','remap.jar',src,dest,mapping,a,b,*args,'--ignoreConflicts')
if not Path('cn.jar').exists():remap('client.jar','cn.jar','cn.tiny','official','named')
if not Path('ic.jar').exists():remap('client.jar','ic.jar','inter.tiny','official','intermediary')
if not Path('server-named.jar').exists():remap(server,'server-named.jar','cn.tiny','official','named')
if not Path('server-inter.jar').exists():remap(server,'server-inter.jar','inter.tiny','official','intermediary')
def compile_java(out,*sources):
    shutil.rmtree(out,ignore_errors=True)
    run('java','-jar','ecj.jar','-21','-proc:none','-warn:none','-cp',
        os.pathsep.join(['cn.jar','mixin.jar','fml.jar','remap.jar',*libs]),'-d',out,*sources)
compile_java('tests',root/'src',root/'test')
run('java','-ea','-cp','tests','RulesTest')
run('java','-ea','-cp',os.pathsep.join(['tests','cn.jar',*libs]),'cycle.CommandTest')
run('java','-ea','-cp',os.pathsep.join(['tests','cn.jar',*libs]),'cycle.PackTest')
selectors={'randomTick':26199,'growCrop':7720,'growWaterPlant':7719,
           'causeFoodExhaustion':7322,'causeFallDamage':5747,'tickPrecipitation':52370,
           'getAverageGrassColor':4962,'getAverageFoliageColor':4966}
mixins=dict(required=True,minVersion='0.8',package='cycle.mixin',compatibilityLevel='JAVA_21',
            mixins=['ServerClock','Growth','BoneMeal','PlayerWeather','Ice','Strike','Precipitation','CommandHook'],
            client=['ClientClock','Colors'],injectors={'defaultRequire':1})
dist=root/'dist'
dist.mkdir(exist_ok=True)
for loader in ['neoforge','fabric']:
    fabric=loader=='fabric'
    shutil.rmtree('src',ignore_errors=True)
    shutil.copytree(root/'src','src')
    if fabric:
        Path('src/cycle/NeoCycle.java').unlink()
        for f in Path('src/cycle/mixin').glob('*.java'):
            s=f.read_text()
            for method,n in selectors.items(): s=s.replace('method="'+method+'"','method="method_'+str(n)+'"')
            for n in ([1574] if f.name=='ClientHooks.java' else [18765,9588,5773]):
                s=s.replace('method="tick"','method="method_'+str(n)+'"',1)
            f.write_text(s)
    compile_java('classes','src')
    if fabric:
        remap('classes','obf.jar','cn.tiny','named','official','cn.jar')
        remap('obf.jar','fabric.jar','inter.tiny','official','intermediary','client.jar')
    out=dist/('Cycle-1.3.0-mc1.21.11-'+loader+'.jar')
    with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as jar:
        jar.write(root/'LICENSE','LICENSE')
        jar.writestr('cycle.mixins.json',json.dumps(mixins,indent=2))
        if fabric:
            with zipfile.ZipFile('fabric.jar') as z:
                for f in z.namelist():
                    if f.endswith('.class'):jar.writestr(f,z.read(f))
            jar.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='cycle',version='1.3.0',
                name='Cycle',environment='*',mixins=['cycle.mixins.json'],
                depends=dict(fabricloader='>=0.18.0',minecraft='1.21.11',java='>=21')),indent=2))
        else:
            for f in Path('classes').rglob('*.class'): jar.write(f,f.relative_to('classes'))
            jar.write(root/'neoforge.mods.toml','META-INF/neoforge.mods.toml')
    run('java','-cp',os.pathsep.join(['tests','remap.jar']),'Check','ic.jar' if fabric else 'cn.jar',out)
    print(out)
    # Optional dedicated distribution. No renderer classes or client mixin targets.
    server_out=out.with_name(out.stem+'-server.jar')
    omit={'cycle/Palette.class', *('cycle/mixin/'+name+'.class' for name in mixins['client'])}
    with zipfile.ZipFile(out) as src,zipfile.ZipFile(server_out,'w',zipfile.ZIP_DEFLATED) as jar:
        for path in src.namelist():
            if path in omit: continue
            data=src.read(path)
            if path=='cycle.mixins.json':
                data=json.dumps({k:v for k,v in mixins.items() if k!='client'},indent=2)
            elif path=='fabric.mod.json':
                data=json.dumps({**json.loads(data),'environment':'server'},indent=2)
            jar.writestr(path,data)
    server_game='server-inter.jar' if fabric else 'server-named.jar'
    run('java','-cp',os.pathsep.join(['tests','remap.jar']),'Check',server_game,server_out,'server')
    # Test the packaged server code, without the universal classes on the classpath.
    test_dir=Path('dedicated-tests/cycle')
    test_dir.mkdir(parents=True,exist_ok=True)
    shutil.copy('tests/cycle/DedicatedTest.class',test_dir)
    test_cp='dedicated-tests'
    if fabric:
        remap(test_cp,'test-obf.jar','cn.tiny','named','official','server-named.jar')
        remap('test-obf.jar','test-inter.jar','inter.tiny','official','intermediary',server)
        test_cp='test-inter.jar'
    run('java','-ea','-cp',os.pathsep.join([test_cp,str(server_out),server_game,*libs]),'cycle.DedicatedTest')
    print(server_out)
