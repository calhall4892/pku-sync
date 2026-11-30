#!/usr/bin/env python3
"""
ExchangePKU Milestone Regression Validator.
Runs locally and in GitHub Actions CI before Gradle compilation to verify:
1. pku_rules.json schema & every regex pattern compiles cleanly.
2. catalog_uk_pku.json schema, unique IDs, all UK ACBS suppliers, and Amber weights.
3. All Android XML resource files are well-formed.
4. Release BuildConfig regulatory gate keeps ENABLE_EXPERIMENTAL_PHE_ESTIMATOR = false.
"""
import glob
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RULES_PATH = ROOT / "core-domain/src/main/resources/pku_rules.json"
CATALOG_PATH = ROOT / "core-domain/src/main/resources/catalog_uk_pku.json"
APP_GRADLE = ROOT / "app/build.gradle.kts"


def validate_rules():
    rules = json.loads(RULES_PATH.read_text(encoding="utf-8"))
    for key in [
        "compound_dish_bypass_patterns",
        "high_risk_threshold_exclusions",
        "aspartame_warning_patterns",
    ]:
        for pat in rules[key]:
            re.compile(pat, re.IGNORECASE)
    for group in rules["category_threshold_patterns"].values():
        for pat in group:
            re.compile(pat, re.IGNORECASE)
    for section in [
        "protein_substitutes",
        "prescribable_acbs_exceptions",
        "prescribable_low_protein",
        "amber_list_weights",
        "green_list_free_foods",
    ]:
        seen = set()
        for item in rules[section]:
            assert item["id"] not in seen, f"Duplicate ID {item['id']} in {section}"
            seen.add(item["id"])
            re.compile(item["pattern"], re.IGNORECASE)
            if item.get("exclude_pattern"):
                re.compile(item["exclude_pattern"], re.IGNORECASE)
    print(f"[OK] pku_rules.json v{rules['schema_version']} validated ({len(rules['amber_list_weights'])} Amber, {len(rules['protein_substitutes'])} Substitutes, {len(rules['prescribable_acbs_exceptions'])} ACBS Exceptions)")


def validate_catalog():
    catalog = json.loads(CATALOG_PATH.read_text(encoding="utf-8"))
    items = catalog["items"]
    assert len(items) >= 80, f"Expected >=80 catalog items, found {len(items)}"
    ids = [i["id"] for i in items]
    assert len(ids) == len(set(ids)), "Duplicate item IDs detected in catalog_uk_pku.json"

    brands = {i.get("brand", "").lower() for i in items}
    required_brands = ["vitaflo", "nutricia", "promin", "loprofin", "mevalia", "taranis", "juvela", "metax", "cambrooke", "galen", "aproten"]
    for b in required_brands:
        assert any(b in x for x in brands), f"Missing required UK ACBS brand: {b}"

    for item in items:
        if item["category"] in ("NSPKU_AMBER", "ACBS_EXCHANGE_EXCEPTION"):
            g = item.get("amber_grams_per_exchange")
            assert g is not None and g > 0, f"Missing positive amber_grams_per_exchange for {item['id']}"
    print(f"[OK] catalog_uk_pku.json v{catalog['catalog_version']} validated ({len(items)} UK PKU items across all ACBS suppliers)")


def validate_xml():
    xml_files = glob.glob(str(ROOT / "app/src/main/**/*.xml"), recursive=True)
    assert len(xml_files) >= 8, "Expected Android XML resources"
    for f in xml_files:
        ET.parse(f)
    print(f"[OK] Validated {len(xml_files)} Android XML files")


def validate_regulatory_gate():
    gradle_text = APP_GRADLE.read_text(encoding="utf-8")
    release_block = re.search(r"release\s*\{(.*?)\n    \}", gradle_text, re.DOTALL)
    assert release_block, "Could not locate release buildType in app/build.gradle.kts"
    assert 'ENABLE_EXPERIMENTAL_PHE_ESTIMATOR", "false"' in release_block.group(1), (
        "SAFETY GATE VIOLATION: release build must set ENABLE_EXPERIMENTAL_PHE_ESTIMATOR = false"
    )
    print("[OK] Regulatory build gate verified (release build disables experimental Phe estimator)")


if __name__ == "__main__":
    validate_rules()
    validate_catalog()
    validate_xml()
    validate_regulatory_gate()
    print("[PASS] All ExchangePKU catalog, schema, XML, and regulatory checks passed.")
