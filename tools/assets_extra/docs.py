import shutil as _shutil

_dst = os.path.join(ROOT, A("docs/DATA_FORMATS.md"))
os.makedirs(os.path.dirname(_dst), exist_ok=True)
_shutil.copyfile(os.path.join(_TOOLS, "..", "DATA_FORMATS.md"), _dst)
