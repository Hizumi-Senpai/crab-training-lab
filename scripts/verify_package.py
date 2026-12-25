#!/usr/bin/env python3
import hashlib
import pathlib
import struct
import zipfile

jars = list(pathlib.Path("build/libs").glob("*.jar"))
assert len(jars) == 1, jars
p = jars[0]
with zipfile.ZipFile(p) as z:
    names = z.namelist()
    assert {struct.unpack(">H", z.read(n)[6:8])[0] for n in names if n.endswith(".class")} == {55}
    assert not any(n.endswith("Test.class") or n.endswith(".jar") for n in names)
    assert {"META-INF/licenses/best-dps.txt", "META-INF/licenses/ctl-catalog-attribution.txt"}.issubset(names)
sha = hashlib.sha256(p.read_bytes()).hexdigest()
p.with_name("SHA256SUMS").write_text(f"{sha}  {p.name}\n")
print(f"{p.name}: {p.stat().st_size} bytes; Java 11 target; attribution present; SHA-256 {sha}")
