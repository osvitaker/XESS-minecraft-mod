import zipfile
import sys

jar_path = sys.argv[1] if len(sys.argv) > 1 else 'build/libs/xess-fabric-mod-1.0.0.jar'
with zipfile.ZipFile(jar_path, 'r') as zf:
    for info in zf.infolist():
        print(f"{info.compress_size:>8}  {info.filename}")
    # Also read fabric.mod.json
    if 'fabric.mod.json' in zf.namelist():
        print("\n--- fabric.mod.json ---")
        print(zf.read('fabric.mod.json').decode('utf-8'))
