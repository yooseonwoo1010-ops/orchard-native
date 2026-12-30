# SPDX-License-Identifier: GPL-3.0-or-later
"""Smoke test in a clean, disposable, audio-disabled Android emulator. No real SIM or calls."""
import xml.etree.ElementTree as ET
import subprocess, time, re
app='dev.orchardnative.panel'
def cmd(*args):
    return subprocess.check_output(['adb','shell',*args],timeout=35).decode().strip()
assert cmd('getprop','ro.kernel.qemu')=='1', 'AVD required'
def ui():
    cmd('uiautomator','dump','/sdcard/phone-ui.xml')
    return list(ET.fromstring(cmd('cat','/sdcard/phone-ui.xml')).iter('node'))
def pick(nodes,label):
    for node in nodes:
        if node.get('package')==app and label in [node.get('text'),node.get('content-desc')]:
            return node
    raise ValueError('No '+label+' among '+str([n.get('text') for n in nodes if n.get('package')==app]))
def point(node):
    l,t,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
    return str((l+r)//2),str((t+b)//2)
nodes=ui()
assert pick(nodes,'Open phone app').get('enabled')=='false'
buttons={k: point(pick(nodes,k)) for k in ('5','0','1','Delete last digit','Open phone app','Test microphone · 4s')}
print('Empty dial disabled, keypad and microphone test found.')
print('Initial route:',[n.get('text') for n in nodes if n.get('text','').startswith('Internet')])
# Only the disposable emulator network changes; never place any calls.
cmd('svc','wifi','disable')
time.sleep(4)
nodes=ui()
print('After virtual Wi-Fi off:',[n.get('text') for n in nodes if n.get('text','').startswith('Internet')])
assert any('Mobile data' in n.get('text','') for n in nodes)
with open('phone-cellular.png','wb') as f:
    subprocess.run(['adb','exec-out','screencap','-p'],stdout=f,check=True)
# Deny access to real device input by running without host audio. Grant only on a fresh AVD.
cmd('pm','grant',app,'android.permission.RECORD_AUDIO')
cmd('input','tap',*buttons['Test microphone · 4s'])
time.sleep(5)
nodes=ui()
pick(nodes,'Test microphone · 4s')
print('Level check finished:',[n.get('text') for n in nodes if n.get('text','').startswith(('No clear','Cannot test','Microphone input'))])
for key in ['5','5','5','0','1','0','1','Delete last digit','0']:
    cmd('input','tap',*buttons[key])
time.sleep(.3)
# Ensure this is still our own activity. ACTION_DIAL opens a confirmation screen only.
assert any(app+'/.PhoneActivity' in line for line in cmd('dumpsys','activity','activities').splitlines() if 'ResumedActivity' in line)
cmd('input','tap',*buttons['Open phone app'])
time.sleep(2)
current=[x for x in cmd('dumpsys','activity','activities').splitlines() if 'ResumedActivity' in x]
print('Dialer handoff:',current[:2])
assert any('dialer' in x.lower() or 'resolveractivity' in x.lower() for x in current)
print('Confirmed handset handoff; no call placed.')
