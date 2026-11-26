# Voice replay recordings

- **ASCEND**, Zhang et al. and HKUST CAiRE. Ten clips from the test split. The source IDs are in `index.json`. [Dataset and paper](https://huggingface.co/datasets/CAiRE/ASCEND), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
- **FLEURS**, Conneau et al. and Google. Three recordings from the `cmn_hans_cn` test split. [Dataset and paper](https://huggingface.co/datasets/google/fleurs), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- **LibriSpeech**, Panayotov et al. Two recordings from `dev-clean`, retrieved via the [Hugging Face sample mirror](https://huggingface.co/datasets/hf-internal-testing/librispeech_asr_dummy). [Corpus](https://www.openslr.org/12), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

The clips were converted to mono signed 16-bit PCM at 16 kHz. `ascend-01259-noise.pcm` attenuates the original and adds seeded Gaussian noise. The derived clip remains CC BY-SA 4.0. `silence.pcm` is generated. The two controls sit outside the main human-recording scores.

The report counts substitutions, insertions and deletions against the source transcript. It counts Han characters and English words as units and ignores punctuation and case. The formatting result uses the same literal transcript for comparison. An intentional removal of filler can appear as an edit.
