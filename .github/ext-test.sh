# Installs a real add-on through the UI, finding buttons by their text.
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  want="$1"
  set -- $(adb shell cat /sdcard/ui.xml | python3 -c '
import re,sys
for n in re.findall(r"<node [^>]*>", sys.stdin.read()):
    want = sys.argv[1]
    if ("android.widget.EditText" in n) if want == "@input" else re.search(r" text=\"%s\"" % re.escape(want), n):
        a,b,c,d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((a+c)//2, (b+d)//2); break
' "$1")
  if [ -n "$1" ]; then adb shell input tap "$1" "$2"; else echo "no button: $want" >> test/errors.txt; fi
}
adb shell am start -n me.anasrizz.youz/.ExtensionsActivity; sleep 6
tap "Install from addons.mozilla.org"; sleep 3
tap "@input"; sleep 2
adb shell input text darkreader; sleep 2
tap "Install"; sleep 25
adb exec-out screencap -p > test/prompt.png
tap "Install"; sleep 15
adb exec-out screencap -p > test/installed.png
