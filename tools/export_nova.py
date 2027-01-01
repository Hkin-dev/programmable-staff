"""Render the five positional cues with Sound Desk. Run manually when the recipe changes."""
from pathlib import Path
import argparse
import json
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
NAMES = dict(disc="birth", spin="vortex", hum="spiral", crush="collapse", flash="burst")
# The four beds use the editor's equal-power seam. The transient has no prefix or crossfade.
QA = """
function loopBuffer(input){
 // Equal-power overlap makes the end of the sustain join the beginning without an attack.
 const n=input.length,k=Math.min(Math.round(SR*.29),Math.floor(n/4));
 const out=new AudioBuffer({length:n-k,numberOfChannels:2,sampleRate:SR});
 for(let c=0;c<2;c++){
  const x=input.getChannelData(c),y=out.getChannelData(c);
  y.set(x.subarray(k));
  for(let i=0;i<k;i++){
   const a=Math.PI*.5*i/(k-1);
   y[n-2*k+i]=Math.cos(a)*x[n-k+i]+Math.sin(a)*x[i];
  }
 }
 return out;
}
async function prepare(data){
 if(Object.keys(data.assets).length||data.cues.length!==5)throw Error('请使用超新星事件分轨工程');
 check(data,{});
 const bank={};
 for(let key of keys){
  const c=data.cues.find(v=>v.event===key);
  if(!c||c.layers.some(l=>!l.synth))throw Error('缺少程序声部 '+key);
  if(c.layers.every(l=>l.mute)){bank[key]=null;continue}
  const b=(await mix(c,{})).buffer;
  bank[key]=key==='flash'?b:loopBuffer(b);
 }
 return bank;
}
async function selfTest() {
 const results = [];
 const names = NAMES_JSON;
 const bank = await prepare(doc);
 for (const [event, suffix] of Object.entries(names)) {
  const b = bank[event];
  if (!b) throw Error('Missing cue: ' + event);
  const mono = new AudioBuffer({numberOfChannels:1, sampleRate:SR, length:b.length});
  const x=mono.getChannelData(0), left=b.getChannelData(0), right=b.getChannelData(1);
  for(let i=0;i<x.length;i++) x[i]=(left[i]+right[i])*.5;
  const name='nova_'+suffix;
  await rpc('export',{name,ext:'ogg',audio:encode(wav(mono))});
  results.push({event,name,frames:x.length});
 }
 await rpc('finish',{text:JSON.stringify(results)});
}
boot();
"""


def render(editor, recipe, output):
    with tempfile.TemporaryDirectory(prefix="nova-render-") as folder:
        run = Path(folder)
        for path in [editor/"音效编辑器.exe", *editor.glob("*.dll")]:
            shutil.copy2(path, run)
        shutil.copytree(editor/"程序", run/"程序")
        # Same UI bridge as the editor's offline tests, in an isolated directory.
        js = "const keys = " + json.dumps(list(NAMES)) + ";\n" + QA.replace("NAMES_JSON", json.dumps(NAMES))
        (run/"程序/qa.js").write_text(js, "utf8")
        dest = run/"工程/可编程法杖/参数合成.sfx.json"
        dest.parent.mkdir(parents=True)
        shutil.copy2(recipe, dest)
        startup = subprocess.STARTUPINFO()
        startup.dwFlags |= subprocess.STARTF_USESHOWWINDOW
        startup.wShowWindow = 0
        subprocess.run([run/"音效编辑器.exe", "--qa"], cwd=run, startupinfo=startup, timeout=100, check=True)
        result = run/"验证/程序合成"
        report = json.loads((result/"report.json").read_text("utf8"))
        if not isinstance(report, list) or len(report) != len(NAMES):
            raise RuntimeError(report)
        output.mkdir(parents=True, exist_ok=True)
        for entry in report:
            name = entry["name"] + ".ogg"
            shutil.copy2(result/name, output/name)
        print(json.dumps(report, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--editor", type=Path, default=ROOT.parent/"音效编辑器")
    parser.add_argument("--recipe", type=Path, default=ROOT/"tools/nova.sfx.json")
    parser.add_argument("--output", type=Path, default=ROOT/"src/main/resources/assets/programmable_staff/sounds")
    args = parser.parse_args()
    render(args.editor, args.recipe, args.output)

