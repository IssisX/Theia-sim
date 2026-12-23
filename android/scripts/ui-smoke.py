#!/usr/bin/env python3
"""Exercise the actual installed Android activity at unfolded and cover-screen sizes."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET
PKG='com.issisx.theia.lab4'
OUT=pathlib.Path('ui-results'); OUT.mkdir(exist_ok=True)

def adb(*args, timeout=45):
    return subprocess.check_output(['adb',*args],timeout=timeout)

def dump():
    try:
        adb('shell','rm','-f','/sdcard/theia-ui.xml')
        adb('shell','uiautomator','dump','--compressed','/sdcard/theia-ui.xml',timeout=35)
        return ET.fromstring(adb('shell','cat','/sdcard/theia-ui.xml'))
    except (subprocess.SubprocessError,ET.ParseError):
        return None

def find(root, text=None, desc=None):
    if root is None:return None
    for node in root.iter('node'):
        if text is not None and ' '.join(node.get('text','').casefold().split())==' '.join(text.casefold().split()):return node
        if desc is not None and node.get('content-desc','').startswith(desc):return node
    return None

def until(text=None,desc=None,timeout=80):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        root=dump()
        # The Google APIs emulator can display a background launcher ANR after
        # changing display geometry. Never dismiss an ANR belonging to THEIA.
        if find(root,text="THEIA Lab isn't responding") is not None:raise AssertionError('THEIA ANR')
        if find(root,text="Pixel Launcher isn't responding") is not None:
            close=find(root,text='Close app')
            if close is None:raise AssertionError('Launcher ANR cannot be dismissed')
            x1,y1,x2,y2=bounds(close);adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2))
            print('Dismissed unrelated Pixel Launcher ANR',flush=True);time.sleep(1);continue
        node=find(root,text,desc)
        if node is not None:return node,root
        time.sleep(.5)
    if root is not None:(OUT/'last-ui.xml').write_bytes(ET.tostring(root,encoding='utf-8'))
    raise AssertionError(f'Not found: {text or desc}')

def bounds(node):
    assert node is not None,'Missing view'
    return tuple(map(int,re.findall(r'\d+',node.get('bounds',''))))

def click(text=None,desc=None):
    node,_=until(text,desc); x1,y1,x2,y2=bounds(node)
    assert x2>x1 and y2>y1,(text,desc,bounds(node))
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2)); time.sleep(.35)

def shot(name):
    (OUT/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    root=dump()
    if root is not None:(OUT/(name+'.xml')).write_bytes(ET.tostring(root,encoding='utf-8'))

def enter(value):
    adb('shell','input','keyevent','123')
    adb('shell','input','keyevent',*(['67']*16))
    adb('shell','input','text',value)

def launch(size):
    # Resize while the app is foreground, not while Pixel Launcher is visible.
    adb('shell','am','start','-W','-n',PKG+'/com.issisx.theia.MainActivity')
    adb('shell','am','force-stop','com.google.android.apps.nexuslauncher')
    adb('shell','wm','size',size); adb('shell','wm','density','320')
    adb('shell','am','force-stop',PKG)
    adb('shell','am','start','-W','-n',PKG+'/com.issisx.theia.MainActivity')
    print('Activity launched at '+size,flush=True)
    until('STAGED',timeout=100)
    _,root=until(desc='Simulation viewport')
    return bounds(find(root,desc='Simulation viewport'))

def scroll_to(text):
    for _ in range(8):
        root=dump()
        if find(root,text=text) is not None:return
        sc=next((n for n in root.iter('node') if n.get('class')=='android.widget.ScrollView'),None) if root is not None else None
        if sc is None:raise AssertionError('No inspector scroll view')
        x1,y1,x2,y2=bounds(sc);x=(x1+x2)//2
        adb('shell','input','swipe',str(x),str(y2-40),str(x),str(y1+40),'350')
    raise AssertionError(f'Not visible after scrolling: {text}')

def assert_visible(root, names):
    for name in names:
        node=find(root,text=name)
        assert node is not None,f'{name} missing'
        x1,y1,x2,y2=bounds(node); assert x2>x1 and y2>y1,(name,bounds(node))

try:
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','0')
    full=launch('1200x1400'); shot('unfolded-default'); click('Experiment')
    _,root=until('Stage new run'); view=bounds(find(root,desc='Simulation viewport')); apply=bounds(find(root,text='Stage new run'))
    assert view[2]-view[0]>=.5*(full[2]-full[0]),(full,view)
    assert view[2]<=apply[0],(view,apply)
    assert_visible(root,['Impact angle','Impact speed','Impactor mass ratio'])
    shot('unfolded-experiment')
    click('Canonical Theia  ▾'); click('Hit-and-run')
    click(desc='Edit Impact angle:')
    until('Set value'); enter('86'); click('Set value'); until('Set value')
    enter('37.5'); click('Set value'); until('37.5')
    click('Stage new run'); until('STAGED'); until('Hit-and-run'); click('Experiment'); until('37.5'); click('Close')
    click('Step'); until('PAUSED'); click('Data'); until('Peak temperature'); shot('unfolded-data'); click('Close')
    click('Focus'); until('Exit focus'); shot('focus'); click('Exit focus'); until('Experiment')
    print('PASS unfolded: non-overlapping inspector, exact parameter validation and staging, step, data and focus')
    full=launch('720x1600'); click('Experiment'); _,root=until('Stage new run')
    view=bounds(find(root,desc='Simulation viewport')); apply=bounds(find(root,text='Stage new run'))
    assert view[3]-view[1]>=.5*(full[3]-full[1]),(full,view)
    assert view[3]<=apply[1],(view,apply)
    shot('cover-split'); click('Expand'); _,root=until('Split'); assert find(root,desc='Simulation viewport') is None
    scroll_to('Random seed'); shot('cover-expanded'); click('Split'); until(desc='Simulation viewport'); click('Close')
    click('Display'); until('VIEW / COLOR FIELD'); click('Close'); click('Timeline'); until('RECORDED STATES'); click('Close')
    print('PASS cover: viewport remains visible, expand and split, display and timeline tabs')
finally:
    try: shot('final-state'); (OUT/'logcat.txt').write_bytes(adb('logcat','-d','-t','1500'))
    finally:
        adb('shell','wm','size','reset'); adb('shell','wm','density','reset')
