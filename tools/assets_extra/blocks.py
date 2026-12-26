_LAMP_STATES = ("off", "standby", "active", "strained", "critical", "lockout")
_LAMP_BLOCKS = ("integrity_matrix", "signal_interface", "threat_relay", "pattern_projector", "frequency_modulator",
                "creative_field_cell")


def _m(name):
    return {"model": "%s:block/%s" % (NS, name)}


for _b in _LAMP_BLOCKS:
    _parts = [{"apply": _m(_b)}]
    _parts += [{"when": {"status": _s}, "apply": _m("status_lamp_%s" % _s)} for _s in _LAMP_STATES]
    if _b == "integrity_matrix":
        _parts += [{"when": {"bars": str(_k)}, "apply": _m("integrity_matrix_bars_%d" % _k)} for _k in range(6)]
    put(A("blockstates/%s.json" % _b), {"multipart": _parts})

put(A("blockstates/regenerator_coil.json"), {"multipart": [{"apply": _m("regenerator_coil")}] + [
    {"when": {"heat": str(_k)}, "apply": _m("regenerator_coil_windings_%d" % _k)} for _k in range(5)]})
