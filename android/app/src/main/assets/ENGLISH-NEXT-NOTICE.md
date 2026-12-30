# English context suggestions

In English mode, the optional pack uses DistilGPT2 to fill available next-word slots when the dictionary lacks a longer matching context. It keeps the dictionary's first choice when one is available. The keyboard runs the model on the device and uses up to 96 characters from the active, eligible editor. Install the ZIP through **Keyboard → Offline packs → Import ZIP**. The model switch is in **Keyboard → Typing and candidates**.

The original [DistilGPT2 model](https://huggingface.co/distilbert/distilgpt2) is distributed under Apache License 2.0. This pack includes the [Xenova INT8 conversion at the pinned revision](https://huggingface.co/Xenova/distilgpt2/tree/a41c10485c18a64b6606729b6a082330cbd8f49e/onnx) and an index derived from the corresponding tokenizer and the keyboard's English continuation vocabulary. See the copy of Apache License 2.0 in the pack.

The Android app includes [ONNX Runtime Android 1.23.2](https://central.sonatype.com/artifact/com.microsoft.onnxruntime/onnxruntime-android/1.23.2), Copyright Microsoft Corporation, supplied under the [MIT License](https://github.com/microsoft/onnxruntime/blob/main/LICENSE). The APK includes its license and third-party notices.

## 中文

在英文模式中，只有词表找不到较长的前文时，模型才补充候选。词表已有首选时保留首选。模型在手机上运行，只读取当前允许联想的输入框中光标前最多 96 个字符。

在「键盘 → 离线增强包」点「导入 ZIP」，选择英文上下文联想包。开关在「键盘 → 输入与候选」。模型来源、运行库和许可见上方链接。
