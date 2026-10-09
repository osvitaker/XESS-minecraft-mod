import zipfile
import os

with zipfile.ZipFile(r'C:\Users\osvit\AppData\Roaming\.minecraft\versions\26.3\26.3.jar', 'r') as z:
    for f in z.namelist():
        if 'CommandEncoder.class' in f:
            data = z.read(f)
            import tempfile
            with tempfile.NamedTemporaryFile(delete=False, suffix='.class') as tmp:
                tmp.write(data)
                tmp.close()
                javap = r'C:\Users\osvit\AppData\Local\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime\java-runtime-epsilon\windows-x64\java-runtime-epsilon\bin\javap.exe'
                os.system(f'"{javap}" -p -s "{tmp.name}"')
