"""Native UI checks. Run only on the disposable Android emulator launched by CI."""
from pathlib import Path
import subprocess as sp
import re
import sys
import time
import xml.etree.ElementTree as ET

package = sys.argv[1]
out = Path("evidence")
def adb(*args):
    return sp.check_output(["adb", *args], text=True, timeout=35).strip()

def shell(*args):
    return adb("shell", *args)

def tap(node):
    x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
    shell("input", "tap", str((x+r)//2), str((y+b)//2))
    time.sleep(.7)

def find(label):
    for _ in range(5):
        shell("uiautomator","dump","/sdcard/window.xml")
        xml=adb("exec-out","cat","/sdcard/window.xml")
        (out/"screen.xml").write_text(xml)
        items=list(ET.fromstring(xml).iter("node"))
        for node in items:
            if node.get('package')==package and label in (node.get("text"),node.get("content-desc")):
                return node
        if any(n.get("text")=="System UI isn't responding" for n in items):
            for n in items:
                if n.get("resource-id")=="android:id/aerr_wait":
                    tap(n)
        time.sleep(.7)
    raise AssertionError(label+" absent. Last UI: "+xml[:1600])

def capture(name):
    screenshot=sp.check_output(["adb","exec-out","screencap","-p"])
    assert screenshot.startswith(b"\x89PNG") and len(screenshot)>15000
    (out/(name+".png")).write_bytes(screenshot)

def start():
    shell("am","start","-W","-n",package+"/.ui.MainActivity")
    time.sleep(1.6)

fields = ["autofill_service","credential_service_primary","credential_service"]
def snapshot():
    return [shell("settings","get","secure",key) for key in fields]

before=snapshot()
start()
find("首选服务")
find("自动填充")
find("通行密钥")
assert "Shizuku 服务" not in (out/"screen.xml").read_text()
capture("home-day")
tap(find("权限设置"))
find("Shizuku 服务")
find("未运行")
find("未授权 · 只读")
assert find("去授权").get("enabled") == "false"
capture("settings-day")
shell("input","keyevent","KEYCODE_BACK")
find("首选服务")
tap(find("权限设置"))
tap(find("返回首选服务"))
find("首选服务")
shell("cmd","uimode","night","yes")
time.sleep(2)
find("首选服务")
capture("home-night")
assert snapshot()==before
print("PASS: permissions, read-only mode, both back actions, night mode and unchanged settings")
