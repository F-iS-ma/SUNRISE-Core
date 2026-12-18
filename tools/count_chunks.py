"""Count occupied Anvil slots without opening the world in Minecraft."""
import argparse
from pathlib import Path


def count(region: Path) -> int:
    if not region.is_dir():
        raise NotADirectoryError(region)
    slots = 0
    for path in region.glob("r.*.*.mca"):
        with path.open("rb") as stream:
            header = stream.read(8192)
        if len(header) != 8192:
            raise ValueError(f"Short region header: {path.name}")
        slots += sum(header[i:i + 4] != bytes(4) for i in range(0, 4096, 4))
    return slots


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("region", type=Path)
    print(count(parser.parse_args().region))
