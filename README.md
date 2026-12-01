# SignGuard AI

SignGuard AI is a graduation project on offline handwritten signature verification. Given three genuine reference signatures and a query image, it estimates whether the query matches the claimed writer. The objective is to measure verification on unseen writers and export a portable encoder for offline Android inference.

## Architecture

```mermaid
flowchart TD
  A["Labeled signatures"] --> B["Writer-disjoint splits"]
  B --> C["OpenCV preprocessing"]
  C --> D["MobileNetV2 shared encoder"]
  C --> E["EfficientNetB0 shared encoder"]
  D --> F["Pair training with contrastive loss"]
  E --> G["Triplet training with cosine margin loss"]
  F --> H["128-D encoder exported to TFLite"]
  G --> H
```

```mermaid
flowchart LR
  A["Three references and one query"] --> B["Preprocess and embed"]
  B --> C["Three cosine scores"]
  C --> D["Maximum score"]
  D --> E["Threshold decision"]
```

## Data and preprocessing

| Dataset | Writers | Images |
| --- | ---: | ---: |
| CEDAR | 55 | 2,640 |
| BHSig260 Bengali | 100 | 5,400 |
| BHSig260 Hindi | 160 | 8,640 |
| Total | 315 | 16,680 |

Writers are split before constructing training examples or verification trials. The triplet notebook also checks raw-file and processed-pixel hashes for exact duplicates across splits. Both final encoders use 224 × 224 RGB-shaped inputs. The pipeline decodes grayscale with Pillow, normalizes polarity, finds ink with inverted Otsu thresholding, crops its bounding box, resizes with aspect ratio preserved, centers on a white canvas, and repeats the grayscale channel three times. MobileNetV2 rescales internally to −1 through 1. EfficientNetB0 uses its built-in preprocessing.

## Metric learning

- **MobileNetV2 Siamese.** Two inputs share one encoder. Contrastive loss reduces Euclidean distance for matching pairs and penalizes nonmatching pairs inside the margin.
- **EfficientNetB0 triplet.** The anchor, genuine positive and negative share one encoder. The cosine margin loss penalizes triplets when the positive is insufficiently closer than the negative. Training includes random negatives and skilled forgeries and uses AdamW.

Both notebooks initialize from ImageNet weights, train the embedding head with the backbone frozen, and then fine-tune the later backbone layers. At evaluation, the L2-normalized 128-dimensional embeddings are scored by cosine similarity. Each query uses the maximum score across its three reference comparisons.

## Held-out test results

| Model and evaluation runtime | Cosine cutoff | Accuracy | ROC AUC | FAR | FRR | F1 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| MobileNetV2, Keras | 0.946139 | 83.53% | 91.86% | 16.37% | 16.57% | 83.52% |
| EfficientNetB0, TFLite | 0.70 | 85.91% | 93.83% | 15.38% | 12.80% | 86.09% |
| EfficientNetB0, TFLite | 0.723280 | 85.91% | 93.83% | 13.29% | 14.88% | 85.80% |

The MobileNetV2 cutoff was selected on validation. The EfficientNetB0 notebook reports both the fixed application cutoff and its validation-calibrated cutoff. Backbones, training objectives, examples, optimizers and evaluation runtimes differ, so the results compare complete configurations. See [evaluation notes](evaluation/README.md) for the notebook evidence.

## Android

The supplied notebooks show TFLite export for offline inference, and the triplet notebook contains a Compose activity with four image inputs and similarity statistics. The target application cutoff is 0.70 for EfficientNetB0. The notebook evaluates that TFLite model through the Python interpreter. Android device validation of the new model remains pending. The [Android notes](android/README.md) describe the available source and integration dependencies.

## Setup and usage

1. Use a Python environment with compatible TensorFlow and OpenCV wheels. Install the notebook dependencies with `python -m pip install -r requirements.txt`.
2. Open either notebook in Jupyter to review the retained evaluation outputs. The source was written for Kaggle and references its input and working directories.
3. To execute the workflow with authorized dataset access, attach the dataset and matching ImageNet weights in Kaggle or adapt the input paths to your local copies. Run preprocessing, splitting, training, validation and test cells in order. The original paths and configuration remain in the notebooks.
4. For Android integration, add the exported model to the complete Android project's assets and match the notebook's preprocessing, tensor types and threshold. Build and verify against known notebook inputs before depending on the app's decisions.

## Limitations and future work

The test sets cover three dataset subsets and may miss changes in capture conditions or forgery techniques. At 0.70, the EfficientNetB0 notebook reports 78.03% skilled-forgery detection. Evaluate on new datasets, compare the two models under identical trial construction and operating criteria, and measure on-device preprocessing parity and latency.

## Credits and asset permissions

Nour Desouky is the project contributor identified in the supplied CV. Additional contributor names and roles await confirmation. See [dataset and model provenance](docs/provenance.md).
