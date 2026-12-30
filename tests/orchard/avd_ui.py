# SPDX-License-Identifier: GPL-3.0-or-later
"""Interact only with the stock immersive tutorial, welcome picker and local device check."""
import re, subprocess, time, sys, xml.etree.ElementTree as ET

def nodes():
    subprocess.run(['adb','shell','uiautomator','dump','/sdcard/test-ui.xml'],check=True,timeout=22)
    view=ET.fromstring(subprocess.check_output(['adb','exec-out','cat','/sdcard/test-ui.xml']))
    return list(view.iter('node'))

def tap(node):
    l,t,r,b=map(int,re.findall(r'\d+',node.attrib['bounds']))
    print('Tapped',node.get('text') or node.get('content-desc'),node.get('bounds'),flush=True)
    subprocess.run(['adb','shell','input','tap',str((l+r)//2),str((t+b)//2)],check=True)
    time.sleep(1)

def pick():
    for tries in range(4):
        ui=nodes()
        ok=next((n for n in ui if n.get('text','').lower()=='got it' and n.get('package')=='com.android.systemui'),None)
        if ok is not None:
            tap(ok)
            continue
        row=next((n for n in ui if n.get('package')=='dev.orchardnative.panel' and n.get('content-desc','').startswith('iOS 27')),None)
        if row is None:
            row=next((n for n in ui if n.get('package')=='dev.orchardnative.panel' and n.get('text','').startswith('iOS 27')),None)
        if row is None:
            raise RuntimeError('No iOS picker row: '+str([n.get('text') for n in ui][:20]))
        if row.get('selected')=='true':
            print('iOS row selected')
            return ui
        tap(row)
    raise RuntimeError('Did not verify iOS selection')

ui=pick()
if sys.argv[1]=='check':
    start=next(n for n in ui if n.get('package')=='dev.orchardnative.panel' and n.get('text')=='Start')
    tap(start)
    ui=nodes()
    labels=[n.get('text','') for n in ui if n.get('package')=='dev.orchardnative.panel']
    print('Local check',labels[:25])
    assert 'iOS' in ' '.join(labels)
