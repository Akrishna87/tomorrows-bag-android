import subprocess, time, re
P='com.akrishna87.tomorrowsbag'
def adb(*a):
    r=subprocess.run(['adb',*a],capture_output=True,text=True); return r.stdout+r.stderr
def ui():
    for _ in range(15):
        adb('shell','uiautomator','dump','/sdcard/u.xml'); x=adb('shell','cat','/sdcard/u.xml')
        if P in x: return x
        time.sleep(2)
    raise SystemExit('app not on screen: '+x[:500])
def tap(t):
    for _ in range(10):
        m=re.search(r'(?:text|content-desc)="[^"]*'+t+r'[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',ui())
        if m:
            a,b,c,d=map(int,m.groups()); adb('shell','input','tap',str((a+c)//2),str((b+d)//2)); time.sleep(2); return
        time.sleep(2)
    raise SystemExit('missing '+t)
def start(): adb('shell','am','start','-W','-n',P+'/.MainActivity'); time.sleep(4)
def ver(): return re.findall(r'versionCode=\d+',adb('shell','dumpsys','package',P))[0]
adb('shell','settings','put','global','hide_error_dialogs','1'); time.sleep(30)
r=adb('install','published.apk'); print('published build:',r); assert 'Success' in r
start(); tap('Math'); tap('All Packed!'); assert 'All packed for tomorrow!' in ui(); print(ver())
r=adb('install','-r','new-key.apk'); print('new key over it:',r); assert 'Success' in r
start(); x=ui(); assert 'All packed for tomorrow!' in x and 'Math' in x; print('data kept',ver())
r=adb('install','-r','old-key.apk'); print('old key over new:',r); assert 'UPDATE_INCOMPATIBLE' in r
r=adb('install','-r','new-key2.apk'); print('second new-key build:',r); assert 'Success' in r
start(); assert 'All packed for tomorrow!' in ui(); print(ver()); print('ALL PASSED')
