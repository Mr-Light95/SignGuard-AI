# Android integration

MainActivity.kt was extracted from the triplet notebook. It requires the original Gradle project and SignatureEngine. EfficientNetB0 expects uint8 input with shape 1 × 224 × 224 × 3 and outputs 128 float32 values. The app uses max cosine similarity over three references at a 0.70 cutoff. Device testing remains pending.
