import subprocess, re, time, os, datetime
import xml.etree.ElementTree as ET
P='com.akrishna87.tomorrowsbag'
os.makedirs('shots',exist_ok=True)
def sh(*a,check=True):
    r=subprocess.run(['adb',*a],capture_output=True,text=True)
    if check and r.returncode: raise SystemExit(f'{a}: {r.stdout}{r.stderr}')
    return r.stdout
def shot(n):
    time.sleep(1)
    with open(f'shots/{n}.png','wb') as f: subprocess.run(['adb','exec-out','screencap','-p'],stdout=f)
def nodes():
    for _ in range(5):
        sh('shell','uiautomator','dump','/sdcard/u.xml',check=False)
        x=sh('shell','cat','/sdcard/u.xml',check=False)
        if x.startswith('<?xml'):
            return [(n.get('text') or n.get('content-desc'),tuple(map(int,re.findall(r'\d+',n.get('bounds'))))) for n in ET.fromstring(x).iter('node')]
        time.sleep(1)
    raise SystemExit('no ui dump')
def find(t,n=0):
    ns=[(x,b) for x,b in nodes() if x]
    f=[b for x,b in ns if x==t] or [b for x,b in ns if t in x]
    return f[n] if len(f)>n else None
def need(t):
    for _ in range(10):
        b=find(t)
        if b: print('OK  ',t,flush=True); return b
        w=find('Wait')
        if w and find("isn't responding"): sh('shell','input','tap',str((w[0]+w[2])//2),str((w[1]+w[3])//2))
        time.sleep(1)
    shot('FAIL'); print([x for x,_ in nodes() if x]); raise SystemExit('MISSING '+t)
def tap(t):
    a,b,c,d=need(t); sh('shell','input','tap',str((a+c)//2),str((b+d)//2)); time.sleep(1)
def scroll_to(t):
    for _ in range(12):
        b=find(t)
        if b and b[3]<2000 and b[3]-b[1]>20: return
        sh('shell','input','swipe','540','1500','540','1000','400'); time.sleep(1)
    shot('FAIL'); raise SystemExit('cannot scroll to '+t)
def start(): sh('shell','am','start','-W','-n',P+'/.MainActivity'); time.sleep(3)

sh('root'); time.sleep(3); sh('wait-for-device')
sh('shell','settings','put','global','auto_time','0')
sh('shell','settings','put','global','hide_error_dialogs','1')
time.sleep(40); sh('shell','am','force-stop','com.google.android.apps.nexuslauncher')
sh('install','old.apk'); start()
tap('Parent'); a=need("Kid's name"); tap("Kid's name"); sh('shell','input','text','Asha'); sh('shell','input','keyevent','4')
tap('Kid'); shot('1-old-kid'); tap('Math'); tap('All Packed!'); need('All packed for tomorrow!'); shot('2-old-saved')
tap('Parent'); scroll_to('Usual weekly plan'); sh('shell','input','swipe','540','1500','540','1100','400'); shot('3-old-weekly')
sh('shell','am','force-stop',P)

print(sh('install','-r','app/build/outputs/apk/release/app-release.apk'))
print(re.findall(r'versionCode=\d+|flags=\[.*?\]',sh('shell','dumpsys','package',P))[:3])
start(); need('All packed for tomorrow!'); need('Math'); shot('4-new-kept-data')
# set the weekly plan for the day after tomorrow, leave the app open, and let a day pass
now=datetime.datetime.strptime(sh('shell','date','+%Y-%m-%d').strip(),'%Y-%m-%d')
day=(now+datetime.timedelta(days=2)).strftime('%a')
tap('Parent'); scroll_to('Usual weekly plan'); sh('shell','input','swipe','540','1500','540','1000','400'); time.sleep(1)
need('Sat'); tap(day); tap('Science'); need('✅'); shot('5-new-weekly')
scroll_to('Tap a subject'); shot('6-new-manage')
tap('Kid'); sh('shell','input','keyevent','3'); time.sleep(1)
t=(now+datetime.timedelta(days=1)).strftime('%m%d1200%Y.00'); sh('shell','date',t); time.sleep(2)
start(); need('Hi, Asha'); need((now+datetime.timedelta(days=2)).strftime('%A')); need('Selected')
n=sum(1 for x,_ in nodes() if x=='Selected'); print('selected tiles',n); assert n==1
shot('7-new-next-day-suggestion')
tap('Anything else'); shot('8-new-keyboard'); need('All Packed!'); sh('shell','input','keyevent','4')
sh('shell','cmd','uimode','night','yes'); time.sleep(2); shot('9-new-dark'); sh('shell','cmd','uimode','night','no')
sh('shell','settings','put','system','accelerometer_rotation','0'); sh('shell','settings','put','system','user_rotation','1'); time.sleep(3); shot('10-new-landscape')
crash=sh('logcat','-d','-b','crash'); print('CRASH LOG:',crash); assert P not in crash
print('ALL PASSED')
