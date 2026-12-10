#!/usr/bin/env python3
"""Check the generated BOM against reactor packaging, optionally after install."""

import argparse
import fnmatch
from pathlib import Path
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def text(element, path, default=""):
    return element.findtext("m:" + path.replace("/", "/m:"), default, NS)


def coordinate(dependency):
    return (
        text(dependency, "groupId"),
        text(dependency, "artifactId"),
        text(dependency, "type", "jar"),
        text(dependency, "classifier"),
    )


def reactor(directory):
    pom = ET.parse(directory / "pom.xml").getroot()
    yield directory, pom
    for module in pom.findall("m:modules/m:module", NS):
        yield from reactor(directory / module.text)


def classifiers(directory, pom):
    for plugin in pom.findall("m:build/m:plugins/m:plugin", NS):
        artifact = text(plugin, "artifactId")
        if artifact == "maven-assembly-plugin":
            for descriptor in plugin.findall(".//m:descriptor", NS):
                assembly = ET.parse(directory / descriptor.text).getroot()
                namespace = {"a": assembly.tag.split("}")[0][1:]}
                formats = assembly.findall("a:formats/a:format", namespace)
                if any(f.text == "jar" for f in formats):
                    yield assembly.findtext("a:id", namespaces=namespace)
        elif artifact == "maven-jar-plugin":
            for execution in plugin.findall("m:executions/m:execution", NS):
                goals = [goal.text for goal in execution.findall("m:goals/m:goal", NS)]
                classifier = text(execution, "configuration/classifier")
                if "jar" in goals and classifier:
                    yield classifier


def check(repository, check_flattened):
    root = ET.parse(ROOT / "pom.xml").getroot()
    version = text(root, "version")
    group = text(root, "groupId")
    bom = ET.parse(ROOT / "querydsl-bom/pom.xml").getroot()
    dependencies = bom.findall("m:dependencyManagement/m:dependencies/m:dependency", NS)
    entries = {coordinate(dependency) for dependency in dependencies}
    assert len(entries) == len(dependencies), "Duplicate BOM coordinates"
    assert text(bom, "parent/version") == version, "BOM parent version differs from reactor"
    for dependency in dependencies:
        assert text(dependency, "version") == "${project.version}", (
            f"{coordinate(dependency)} must follow the BOM version"
        )

    sundr = root.find(
        "m:build/m:plugins/m:plugin[m:artifactId='sundr-maven-plugin']", NS
    )
    excludes = [
        exclude.text
        for exclude in sundr.findall(".//m:modules/m:excludes/m:exclude", NS)
    ]
    expected = set()
    for directory, pom in reactor(ROOT):
        artifact = text(pom, "artifactId")
        module_version = text(pom, "version", text(pom, "parent/version"))
        assert module_version == version, f"{artifact} has version {module_version}, not {version}"
        packaging = text(pom, "packaging", "jar")
        if packaging == "pom" or any(
            fnmatch.fnmatchcase(f"{group}:{artifact}", pattern) for pattern in excludes
        ):
            continue
        kind = "maven-plugin" if packaging == "maven-plugin" else "jar"
        expected.add((group, artifact, kind, ""))
        expected.update((group, artifact, "jar", c) for c in classifiers(directory, pom))
    modules = {e for e in expected if not e[3]}
    assert modules <= entries, f"Modules missing from BOM: {sorted(modules - entries)}"
    unbuilt = sorted(entries - expected)
    for entry in unbuilt:
        print(f"warning: BOM entry is not packaged by the reactor: {':'.join(entry)}")

    if repository or check_flattened:
        flattened_path = ROOT / "querydsl-bom/target/.flattened-pom.xml"
        flattened = ET.parse(flattened_path).getroot()
        published = flattened.findall(
            "m:dependencyManagement/m:dependencies/m:dependency", NS
        )
        assert flattened.find("m:parent", NS) is None, "Published BOM must be standalone"
        assert text(flattened, "version") == version
        assert len(published) == len(dependencies)
        assert {coordinate(d) for d in published} == entries
        for dependency in published:
            assert text(dependency, "version") == version, (
                f"Unresolved or mismatched published version: {coordinate(dependency)}"
            )
    if repository:
        installed_bom = (
            repository / group.replace(".", "/") / "querydsl-bom" / version
            / f"querydsl-bom-{version}.pom"
        )
        assert installed_bom.read_bytes() == flattened_path.read_bytes(), (
            "Installed BOM differs from the flattened BOM"
        )
        for group, artifact, kind, classifier in entries & expected:
            suffix = f"-{classifier}" if classifier else ""
            extension = "jar" if kind == "maven-plugin" else kind
            path = (
                repository / group.replace(".", "/") / artifact / version
                / f"{artifact}-{version}{suffix}.{extension}"
            )
            assert path.is_file(), f"BOM-managed artifact not installed: {path}"

    print(f"BOM manages {len(entries)} coordinates at {version}, {len(entries & expected)} packaged")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--flattened", action="store_true", help="Also check the flattened BOM")
    parser.add_argument("--repository", type=Path, help="Local Maven repository after install")
    args = parser.parse_args()
    check(args.repository, args.flattened)
