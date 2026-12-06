#!/usr/bin/env python3
"""Generate a large recordings XML file for streaming/performance testing."""

import argparse
from pathlib import Path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("count", type=int, help="number of <RECORDING> elements")
    parser.add_argument("output", type=Path, help="destination XML file")
    parser.add_argument("--artists", type=int, default=5, help="number of distinct artists")
    parser.add_argument("--year", type=int, default=2026, help="year appended to each title")
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    if args.count < 1:
        raise SystemExit("count must be at least 1")
    if args.artists < 1:
        raise SystemExit("--artists must be at least 1")

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8", newline="\n") as out:
        out.write('<?xml version="1.0" encoding="UTF-8"?>\n')
        out.write("<SDEG-PLAYED-RECORDINGS>\n")
        out.write("    <HEADER>\n")
        out.write("        <FILE-ID>Generated performance test</FILE-ID>\n")
        out.write("        <SDEG-VERSION>2.5</SDEG-VERSION>\n")
        out.write("        <COLLECTING-SOCIETY>AIS</COLLECTING-SOCIETY>\n")
        out.write("        <CLAIMING-SOCIETY>AIS</CLAIMING-SOCIETY>\n")
        out.write(f"        <DISTRIBUTION-YEAR-START>{args.year - 1}</DISTRIBUTION-YEAR-START>\n")
        out.write(f"        <DISTRIBUTION-YEAR-END>{args.year}</DISTRIBUTION-YEAR-END>\n")
        out.write(f"        <NUMBER-OF-RECORDINGS>{args.count}</NUMBER-OF-RECORDINGS>\n")
        out.write("    </HEADER>\n")
        out.write("    <RECORDINGS>\n")
        for index in range(args.count):
            artist = index % args.artists
            out.write("        <RECORDING>\n")
            out.write(
                "            <RECORDING-LOCAL-ID-COLLECTING-SOCIETY>"
                f"generated-{index:09d}"
                "</RECORDING-LOCAL-ID-COLLECTING-SOCIETY>\n"
            )
            out.write(
                "            <RECORDING-TITLE-COLLECTING-SOCIETY>"
                f"Generated Song {index} {args.year}"
                "</RECORDING-TITLE-COLLECTING-SOCIETY>\n"
            )
            out.write("            <MAIN-ARTISTS>\n")
            out.write(
                "                <MAIN-ARTIST>\n"
                "                    <MAIN-ARTIST-NAME-COLLECTING-SOCIETY>"
                f"Artist {artist}"
                "</MAIN-ARTIST-NAME-COLLECTING-SOCIETY>\n"
                "                </MAIN-ARTIST>\n"
            )
            out.write("            </MAIN-ARTISTS>\n")
            out.write("        </RECORDING>\n")
        out.write("    </RECORDINGS>\n")
        out.write("</SDEG-PLAYED-RECORDINGS>\n")

    size_mb = args.output.stat().st_size / (1024 * 1024)
    print(f"Wrote {args.count:,} recordings to {args.output} ({size_mb:.1f} MiB)")


if __name__ == "__main__":
    main()
