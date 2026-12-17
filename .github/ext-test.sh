# Installs a real add-on through the UI, finding buttons by their text.
tap() {
  want="$1"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  set -- $(adb shell cat /sdcard/ui.xml | python3 -c '
import re,sys
for n in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if " text=\"%s\"" % sys.argv[1] in n:
        a,b,c,d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((a+c)//2, (b+d)//2); break
' "$want")
  if [ -n "$1" ]; then adb shell input tap "$1" "$2"; else echo "no button: $want" >> test/errors.txt; fi
}
adb shell am start -n me.anasrizz.youz/.ExtensionsActivity; sleep 6
adb exec-out screencap -p > test/extensions.png
tap "Dark Reader"; sleep 30
adb exec-out screencap -p > test/prompt.png
tap "Install"; sleep 15
adb exec-out screencap -p > test/installed.png
tap "Search Mozilla add-ons"; sleep 3
tap "Name or purpose"; sleep 2
adb shell input text sponsor; sleep 1
tap "Search"; sleep 15
adb exec-out screencap -p > test/search.png
