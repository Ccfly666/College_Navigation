"""One-time offline sklearn/Jieba model migration. Not used by Spring Boot at runtime.
Usage: python scripts/export_sentiment_model.py --model trained_bayes_classifier.pkl --dictionary /path/userdict.txt --stopwords /path/stopwords.txt
Only load a trusted pickle. Run in the environment matching the original sklearn model.
"""
import argparse
import hashlib
import json
import shutil
from pathlib import Path
import joblib
import jieba

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--model", type=Path, required=True)
parser.add_argument("--dictionary", type=Path, required=True)
parser.add_argument("--stopwords", type=Path, required=True)
args = parser.parse_args()
out = Path(__file__).resolve().parents[2] / "src/main/resources/sentiment"
out.mkdir(parents=True, exist_ok=True)
model = joblib.load(args.model)
vectorizer = model.named_steps["count_vec"]
classifier = model.named_steps["mnb"]
export = {
    "classes": [int(label) for label in classifier.classes_],
    "vocabulary": vectorizer.vocabulary_,
    "logPrior": classifier.class_log_prior_.tolist(),
    "logLikelihood": classifier.feature_log_prob_.tolist(),
}
(out / "model.json").write_text(json.dumps(export, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
jieba.load_userdict(str(args.dictionary))
# Python derives frequencies for bare words; Java requires explicit values for equivalent segmentation.
words = [line.split()[0] for line in args.dictionary.read_text(encoding="utf-8").splitlines() if line.strip()]
(out / "userdict.txt").write_text("\n".join(word + " " + str(jieba.dt.FREQ[word]) for word in words) + "\n", encoding="utf-8")
if args.stopwords.resolve() != (out / "stopwords.txt").resolve():
    shutil.copyfile(args.stopwords, out / "stopwords.txt")
print("Exported", len(export["vocabulary"]), "features; source SHA-256:", hashlib.sha256(args.model.read_bytes()).hexdigest())
