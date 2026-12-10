from decimal import Decimal as D

MODEL_VERSION = "research-2021-v1"
CONFIGURATION = {
    "conifer": {"temperature": D("31.669"), "intercept": D("11.027"), "humidity": D("4.387"),
                "si": list(map(D, "0.4575 0.6325 0.2815 0.5040 1.0135 1.0150 0.9745 0.8200 0.8350 1.1475 0.7255 1.0110".split()))},
    "broadleaf": {"temperature": D("9.587"), "intercept": D("19.804"), "humidity": D("1.3734"),
                  "si": list(map(D, "0.6885 0.9995 0.4930 0.9385 0.9165 0.8540 0.7520 0.7980 0.7875 0.8560 0.6805 0.8925".split()))},
    "referenceNgSm3": D("1500"), "lowTemperatureC": D("-4"),
    "experimental": True, "validatedTemperatureRange": None,
}


def same_configuration(value):
    if not isinstance(value, dict) or value.keys() != CONFIGURATION.keys():
        return False
    for key in ("conifer", "broadleaf"):
        row = value.get(key)
        if not isinstance(row, dict) or row.keys() != CONFIGURATION[key].keys():
            return False
        for field in ("temperature", "intercept", "humidity"):
            if D(str(row[field])) != CONFIGURATION[key][field]:
                return False
        if not isinstance(row["si"], list) or list(map(lambda v: D(str(v)), row["si"])) != CONFIGURATION[key]["si"]:
            return False
    return (D(str(value["referenceNgSm3"])) == D("1500")
            and D(str(value["lowTemperatureC"])) == D("-4")
            and value["experimental"] is True and value["validatedTemperatureRange"] is None)
