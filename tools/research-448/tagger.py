"""Spike #466: the OpenNLP part-of-speech tagger, run once per batch through its command line tool."""
import subprocess
from pathlib import Path

from common import WORK

DL = WORK / "466/dl"
JAR = DL / "opennlp/opennlp-tools-2.5.13.jar"
MODEL = DL / "x/opennlp/opennlp-en-ud-ewt-pos-1.3-2.5.4.bin"
SLF4J = next((DL / "x/languagetool").glob("*/libs/slf4j-api.jar"))
SOURCE = Path(__file__).with_name("Tag.java")


def tag(sentences, model=MODEL, probs=False):
    """sentences: lists of tokens. Returns one tag list per sentence."""
    text = "\n".join(" ".join(s) for s in sentences) + "\n"
    out = subprocess.run(["java", "-Xmx1g", "-cp", f"{JAR}:{SLF4J}", str(SOURCE), str(model), *(["probs"] if probs else [])],
                         input=text, capture_output=True, text=True, check=True).stdout
    tags = [l.split(" ") if l else [] for l in out.split("\n")[:len(sentences)]]
    if probs:
        tags = [[(t.rsplit("/", 1)[0], float(t.rsplit("/", 1)[1])) for t in ts] for ts in tags]
    if len(tags) != len(sentences):
        raise RuntimeError(f"tagger returned {len(tags)} lines for {len(sentences)} sentences")
    return tags
