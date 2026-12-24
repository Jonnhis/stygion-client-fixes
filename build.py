from pathlib import Path
import subprocess, tempfile, os
root = Path(__file__).resolve().parent
# Needs the modpack installed in Prism Launcher. Override with PRISM=<launcher folder> and INSTANCE=<instance name>.
prism = Path(os.environ.get('PRISM', Path.home()/'Library/Application Support/PrismLauncher'))
mc = prism/'instances'/os.environ.get('INSTANCE','STYGION Aeronautics - Create Aeronautics, Airships and Quests')/'minecraft'
bin = Path(os.environ.get('JAVA_HOME') or prism/'java/temurin21-stygion/Contents/Home')/'bin'
libs = list((prism/'libraries').rglob('*.jar'))
cp = [next(x for x in libs if x.match(name)) for name in [
    'neoforge-21.1.268-client.jar','neoforge-21.1.268-universal.jar',
    'client-1.21.1-20240808.144430-srg.jar','loader-4.0.45.jar','sponge-mixin-0.16.4*.jar','bus-8*.jar',
    'brigadier-1*.jar','datafixerupper-8*.jar','authlib-6*.jar','mergetool-2.0.7-api.jar','commons-lang3-*.jar','fastutil-8*.jar','joml-1*.jar','asm-tree-9*.jar','asm-9*.jar']]
cp += [next((mc/'mods').glob(n)) for n in ['irons_spellbooks-*.jar','emi-1*.jar','moreculling-*.jar','dynamiccrosshair-*.jar','kubejs-neoforge-*.jar','journeymap-neoforge-*.jar']]
cp += [next(x for x in libs if x.match(n) and 'natives' not in x.name) for n in ['lwjgl-3.3.3*.jar','lwjgl-opengl-3.3.3*.jar']]
with tempfile.TemporaryDirectory() as out:
    subprocess.run([bin/'javac','--release','21','-proc:none','-cp',os.pathsep.join(map(str,cp)),
        '-d',out,*sorted((root/'src').rglob('*.java'))],check=True)
    subprocess.run([bin/'jar','cf',root/'stygionclientfixes-1.0.0.jar','-C',out,'.','-C',root/'resources','.'],check=True)
