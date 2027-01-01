from pathlib import Path
import os, re, sys, subprocess as sp, zipfile, shutil, concurrent.futures as cf

home = Path(__file__).resolve().parent
root = home.parent
src = root / "src/main/java"
libs = Path(os.getenv("MC_LIBRARIES", root / "build/neo-libraries/libs")).resolve()
jdk = Path(os.environ["JAVA_HOME"]) / "bin"
javac = jdk / ("javac.exe" if os.name == "nt" else "javac")
cache = (
    Path(os.getenv("GRADLE_USER_HOME", Path.home() / ".gradle"))
    / "caches/modules-2/files-2.1"
)
targets = {
    "1.21.1": "21.1.228",
    "1.21.2": "21.2.1-beta",
    "1.21.3": "21.3.100",
    "1.21.4": "21.4.161",
    "1.21.5": "21.5.101",
    "1.21.6": "21.6.20-beta",
    "1.21.7": "21.7.25-beta",
    "1.21.8": "21.8.52",
    "1.21.9": "21.9.16-beta",
    "1.21.10": "21.10.64",
    "1.21.11": "21.11.45",
}


def classpath(v, build):
    if v == "1.21.1":
        return (root / "build/matrix/1.21.1/classpath.txt").read_text(encoding="utf8")
    cp = [next((cache / "org.jetbrains/annotations/24.1.0").rglob("*.jar"))]
    cp.extend(
        libs / s
        for s in (home / f"{v}.txt").read_text(encoding="utf8").splitlines()
        if s
    )
    missing = [str(s) for s in cp if not s.is_file()]
    if missing:
        raise FileNotFoundError(
            "Missing loader libraries for " + v + ": " + ", ".join(missing)
        )
    neo = next(s for s in cp if s.name.endswith("-universal.jar"))
    with zipfile.ZipFile(neo) as z:
        path = next(
            x for x in z.namelist() if "/mixinextras-" in x and x.endswith(".jar")
        )
        mix = build / Path(path).name
        mix.write_bytes(z.read(path))
    cp.insert(3, mix)
    return os.pathsep.join(p.as_posix() for p in cp)


def compile(target, out, adapt=None):
    if target not in targets:
        raise ValueError(target)
    v = target
    out.mkdir(parents=True, exist_ok=True)
    cp = classpath(v, out)
    (out / "cp.txt").write_text(cp, encoding="utf8")
    minor = int(v.split(".")[-1])
    v = "1.21.8" if int(v.split(".")[-1]) <= 8 else ("1.21.10" if v == "1.21.9" else v)
    from neo import transform as neo

    files = {}
    for p in src.rglob("*.java"):
        if "datagen" in p.parts:
            continue
        f = p.relative_to(src)
        text = p.read_text(encoding="utf-8-sig")
        if minor == 1:
            files[f] = text
            continue
        text = neo(p.stem, text, v, minor)
        if minor == 9 and p.stem == "BlastMining":
            text = text.replace(
                "onDestroyedByPlayer(level, pos, player, player.getMainHandItem(),",
                "onDestroyedByPlayer(level, pos, player,",
            )
        if text and p.stem in ("SolarSky", "CultivatedSky"):
            text = re.sub(
                r"GL11\.glTexImage2D\(GL11\.GL_TEXTURE_2D, 0, GL30\.GL_RGBA32F, (.*?), 0,\s*GL11\.GL_RGBA, GL11\.GL_FLOAT, 0L\);",
                r"SkyUpload.allocate(\1);",
                text,
            )
            text = re.sub(
                r"GL11\.glTexSubImage2D\(GL11\.GL_TEXTURE_2D, 0, 0, 0, (.*?),\s*GL11\.GL_RGBA, GL11\.GL_FLOAT, ",
                r"SkyUpload.upload(\1, ",
                text,
            )
            text = text.replace(
                "MemoryUtil.memAllocFloat(4*width*height)",
                "MemoryUtil.memCallocFloat(4*width*height)",
            )
            if "SkyUpload.upload(" not in text or "SkyUpload.allocate(" not in text:
                raise ValueError(p)
        if text:
            files[f] = text
    for layer in [] if minor == 1 else ["common", "neo", v]:
        for p in (home / "overlays" / layer).rglob("*.java"):
            text = p.read_text(encoding="utf-8-sig")
            f = (
                Path(re.search(r"package ([\w.]+);", text)[1].replace(".", "/"))
                / p.name
            )
            if p.stem == "StaffHeldItemMixin" and v == "1.21.8":
                text = text.replace("SubmitNodeCollector", "MultiBufferSource")
            if p.stem == "StaffDispatchMixin" and v == "1.21.8":
                text = text.replace(
                    'method="submit"',
                    'method="render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V"',
                )
                text = text.replace(
                    " net.minecraft.client.renderer.state.CameraRenderState camera,", ""
                ).replace(
                    "SubmitNodeCollector nodes,",
                    "MultiBufferSource nodes,int light,net.minecraft.client.renderer.entity.EntityRenderer<?,?> renderer,",
                )
                text = text.replace(
                    'value="FIELD",target="Lnet/minecraft/client/renderer/entity/state/EntityRenderState;shadowPieces:Ljava/util/List;"',
                    'value="INVOKE",target="Lnet/minecraft/client/Options;entityShadows()Lnet/minecraft/client/OptionInstance;"',
                )
            if p.stem == "StaffHeldLayerMixin":
                if v == "1.21.8":
                    text = text.replace(
                        "submitArmWithItem", "renderArmWithItem"
                    ).replace("SubmitNodeCollector", "MultiBufferSource")
                if v == "1.21.11":
                    text = text.replace(
                        "HumanoidArm side",
                        "net.minecraft.world.item.ItemStack stack,HumanoidArm side",
                    ).replace("state,item,side", "state,item,stack,side")
            if p.stem == "WorldViewMixin" and v == "1.21.8":
                text = text.replace("Matrix4f culling,", "")
            if p.stem == "WorldView" and v == "1.21.11":
                text = text.replace("eye.getPosition()", "eye.position()")
            if p.stem == "ShotRenderer":
                if v == "1.21.8":
                    text = text[: text.index("    @Override public void submit")] + (
                        home / "overlays/1.21.8-bridge.txt"
                    ).read_text(encoding="utf8")
                if v == "1.21.11":
                    text = text.replace(
                        "renderer.RenderType.", "renderer.rendertype.RenderTypes."
                    )
            files[f] = (
                text.replace("ResourceLocation", "Identifier").replace(
                    ".location()", ".identifier()"
                )
                if v == "1.21.11"
                else text
            )
    from early import backport

    if 1 < minor < 8:
        files = backport(files, minor, src)
    if adapt is not None:
        files = adapt(target, files)
    for f, text in files.items():
        dest = out / "src" / f
        dest.parent.mkdir(exist_ok=True, parents=True)
        dest.write_text(text, encoding="utf8")
    classes = out / "classes"
    if classes.exists():
        if not classes.resolve().is_relative_to((root / "build").resolve()):
            raise ValueError(classes)
        assert classes.resolve().parent == out.resolve() and classes.name == "classes"
        shutil.rmtree(classes)
    args = [
        "--release",
        "21",
        "-encoding",
        "UTF-8",
        "-proc:none",
        "-Xmaxerrs",
        "10000",
        "-d",
        "classes",
        "-classpath",
        cp,
    ] + ["src/" + f.as_posix() for f in files]
    (out / "args.txt").write_text(
        "\n".join('"' + x + '"' for x in args), encoding="utf8"
    )
    r = sp.run(
        [
            javac,
            "-J-XX:ActiveProcessorCount=3",
            "-J-Xmx1200m",
            "-J-Duser.language=en",
            "-J-Dfile.encoding=UTF-8",
            "-J-Duser.country=US",
            "@args.txt",
        ],
        cwd=out,
        stdout=sp.PIPE,
        stderr=sp.STDOUT,
    )
    log = r.stdout.decode("utf8", "replace").replace("\r", "")
    (out / "compile.log").write_text(log, encoding="utf8")
    if r.returncode:
        print(target, log.splitlines()[-1], flush=True)
    print(target, len(files), "sources, javac exit", r.returncode, flush=True)
    return r.returncode


if __name__ == "__main__":

    def run(target):
        return compile(target, root / "build/matrix" / target)

    with cf.ThreadPoolExecutor(2) as pool:
        sys.exit(max(pool.map(run, sys.argv[1:] or targets)))
