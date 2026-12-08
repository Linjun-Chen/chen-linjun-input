#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Local Windows dictation with an editable draft and explicit formatting."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, replace
from locale import getlocale
from pathlib import Path
from queue import Empty, SimpleQueue
from subprocess import CalledProcessError, TimeoutExpired
from threading import Event
import sys
import tkinter as tk
from tkinter import filedialog, ttk

from dictation_probe import (
    MODELS, PARAKEET_MODEL, RATE, TranscriptFormatter, decode, energy_review_decoder, letter_review_decoder,
    mandarin_review_decoder, mandarin_review_recognizer, number_review_decoders, recognizer, recording,
)
from speech_detection import SpeechDecision, SpeechDetector


RECORD_LIMIT_SECONDS = 180
MODEL_BY_MODE = {
    "auto": "sensevoice", "zh": "sensevoice", "en": "sensevoice",
    "x-asr": "x-asr", PARAKEET_MODEL: PARAKEET_MODEL,
}


def capture(stop):
    # Opening a file and starting the window work without loading the microphone library.
    import sounddevice

    rate = round(sounddevice.query_devices(kind="input")["default_samplerate"])
    pcm = bytearray()
    remaining = RECORD_LIMIT_SECONDS * rate
    with sounddevice.RawInputStream(samplerate=rate, channels=1, dtype="int16") as stream:
        while remaining and not stop.is_set():
            frames = min(rate // 20, remaining)
            block, overflowed = stream.read(frames)
            if overflowed:
                raise RuntimeError("Microphone samples were dropped. Start a new recording.")
            pcm.extend(block)
            remaining -= frames
    return bytes(pcm), rate


@dataclass(frozen=True)
class RecordingToReview:
    pcm: bytes
    rate: int


@dataclass(frozen=True)
class TermReview:
    raw: str
    displayed: str
    suggestions: dict[int, str]
    accepted: frozenset[int] = frozenset()
    alternate: str | None = None

    def remaining(self):
        return [index for index in self.suggestions if index not in self.accepted]


class DictationWindow:
    def __init__(self, root, model_dir, model, language, chinese, initial_file=None, insert_shortcut=False,
                 record_shortcut=False, number_review_dir=None, review_speech_model_dir=None, mandarin_review_dir=None,
                 *, record_key="R", insert_key="D", english_accuracy_dir=None):
        self.root = root
        self.chinese = chinese
        self.number_review_dir = number_review_dir
        self.mandarin_review_dir = mandarin_review_dir
        self.closing = Event()
        self.model_paths = {model: model_dir}
        if model != "sensevoice" and review_speech_model_dir is not None:
            self.model_paths["sensevoice"] = review_speech_model_dir
        if model != PARAKEET_MODEL and english_accuracy_dir is not None:
            self.model_paths[PARAKEET_MODEL] = english_accuracy_dir
        self.mode = language if model == "sensevoice" else model
        self.mode_labels = {
            "auto": self.t("自动", "Automatic"),
            "zh": self.t("普通话", "Mandarin"),
            "en": self.t("英语", "English"),
            "x-asr": self.t("中英混说", "Chinese + English"),
            PARAKEET_MODEL: self.t("英语（精准）", "Precision English"),
        }
        self.engine = None
        self.number_engine = None
        self.mandarin_engine = None
        self.original = ""
        self.rehear = None
        self.speech_detector = SpeechDetector()
        self.pending_recording = None
        self.pending_formula = None
        self.term_review = None
        self.done = None
        self.stop = None
        self.results = SimpleQueue()
        self.status = tk.StringVar(root)
        self.shortcut = None

        title = self.t("随身输入 · 听写", "Suishen Input · Dictation")
        root.title(title)
        root.minsize(460, 330)
        root.geometry("620x440")
        root.protocol("WM_DELETE_WINDOW", self.close)
        panel = ttk.Frame(root, padding=20)
        panel.pack(expand=True, fill="both")
        ttk.Label(panel, text=title, font=("Segoe UI", 17, "bold")).pack(anchor="w")
        ttk.Label(panel, text=self.t("点「整理」检查公式和术语。", "Choose Format to review formulas and terms.")).pack(
            anchor="w", pady=(4, 12),
        )

        language_controls = ttk.Frame(panel)
        language_controls.pack(fill="x", pady=(0, 10))
        ttk.Label(language_controls, text=self.t("识别语言", "Speech language")).pack(side="left")
        self.mode_picker = ttk.Combobox(language_controls, width=18, state="readonly")
        self.mode_picker.pack(side="left", padx=8)
        self.mode_picker.bind("<<ComboboxSelected>>", self.select_mode)
        self.add_pack_button = ttk.Button(language_controls, text=self.t("添加语音包", "Add speech pack"),
                                         command=self.add_pack)
        self.add_pack_button.pack(side="left")

        controls = ttk.Frame(panel)
        controls.pack(fill="x")
        self.record_button = ttk.Button(controls, command=self.toggle_recording)
        self.record_button.pack(side="left")
        self.file_button = ttk.Button(controls, text=self.t("打开 WAV", "Open WAV"), command=self.choose_file)
        self.file_button.pack(side="left", padx=(8, 0))
        self.retry_button = ttk.Button(controls, text=self.t("仍然识别", "Transcribe anyway"),
                                       command=self.retry_recording)

        editor_frame = ttk.Frame(panel)
        editor_frame.pack(fill="both", expand=True, pady=12)
        self.editor = tk.Text(editor_frame, wrap="word", undo=True, font=("Segoe UI", 12), padx=10, pady=10)
        scrollbar = ttk.Scrollbar(editor_frame, orient="vertical", command=self.editor.yview)
        self.editor.configure(yscrollcommand=scrollbar.set)
        scrollbar.pack(side="right", fill="y")
        self.editor.pack(side="left", expand=True, fill="both")

        self.review_row = ttk.Frame(panel)
        self.review_picker = ttk.Combobox(self.review_row, state="readonly", width=10)
        self.review_picker.bind("<<ComboboxSelected>>", self.select_formula)
        self.review_label = ttk.Label(self.review_row, wraplength=315)
        self.review_label.pack(side="left", fill="x", expand=True)
        self.apply_button = ttk.Button(self.review_row, text=self.t("采用公式", "Apply formula"), command=self.apply_formula)
        self.apply_button.pack(side="right")

        self.term_row = ttk.Frame(panel)
        self.term_picker = ttk.Combobox(self.term_row, state="readonly", width=26)
        self.term_picker.pack(side="left", fill="x", expand=True)
        self.term_button = ttk.Button(self.term_row, text=self.t("采用此术语", "Apply term"), command=self.apply_term)
        self.term_button.pack(side="right", padx=(8, 0))

        self.actions = ttk.Frame(panel)
        self.actions.pack(fill="x")
        self.format_button = ttk.Button(self.actions, text=self.t("整理", "Format"), command=self.format)
        self.format_button.pack(side="left")
        self.restore_button = ttk.Button(self.actions, text=self.t("换回原稿", "Restore draft"), command=self.restore)
        self.restore_button.pack(side="left", padx=(8, 0))
        self.copy_button = ttk.Button(self.actions, text=self.t("复制", "Copy"), command=self.copy)
        self.copy_button.pack(side="right")
        tips = []
        if insert_shortcut or record_shortcut:
            from windows_insert import DictationShortcuts

            self.shortcut = DictationShortcuts(insert=insert_shortcut, record=record_shortcut,
                                               insert_key=insert_key, record_key=record_key)
        if record_shortcut:
            record_combo = f"Ctrl+Alt+{record_key}"
            tips.append(self.t(f"在支持的编辑框按 {record_combo} 开始或停止录音。",
                               f"Press {record_combo} in a supported editor to start or stop recording.")
                        if self.shortcut.record_available else
                        self.t(f"{record_combo} 当前不可用。请点「开始录音」。",
                               f"{record_combo} is unavailable. Use Record."))
        if insert_shortcut:
            insert_combo = f"Ctrl+Alt+{insert_key}"
            tips.append(self.t(f"核对稿件后，回到编辑光标按 {insert_combo} 插入。",
                               f"Review the draft, then press {insert_combo} at the editor caret.")
                        if self.shortcut.insert_available else
                        self.t(f"{insert_combo} 当前不可用。请用「复制」。",
                               f"{insert_combo} is unavailable. Use Copy."))
        for tip in tips:
            ttk.Label(panel, text=tip, wraplength=570).pack(anchor="w", pady=(10, 0))
        ttk.Label(panel, textvariable=self.status, wraplength=420).pack(anchor="w", pady=(10, 0))

        self.formatter = TranscriptFormatter()
        self.jobs = ThreadPoolExecutor(max_workers=2, thread_name_prefix="suishen-dictation")
        self.formatter_startup = self.jobs.submit(self.formatter.prepare)
        self.load_mode(self.mode, model_dir, initial_file)
        self.poll_id = root.after(30, self.poll)

    def t(self, zh, en):
        return zh if self.chinese else en

    def update_controls(self):
        ready = self.engine is not None and self.done is None
        recording = self.stop is not None and not self.stop.is_set()
        self.visible_modes = [mode for mode, model in MODEL_BY_MODE.items() if model in self.model_paths]
        self.mode_picker.configure(values=[self.mode_labels[mode] for mode in self.visible_modes],
                                   state="readonly" if self.done is None else "disabled")
        self.mode_picker.current(self.visible_modes.index(self.mode))
        self.record_button.configure(text=self.t("停止并识别", "Stop and transcribe") if recording
                                     else self.t("开始录音", "Record"))
        controls = ((self.record_button, ready or recording), (self.file_button, ready),
                    (self.add_pack_button, self.done is None),
                    (self.format_button, ready), (self.restore_button, ready and bool(self.original)),
                    (self.copy_button, ready), (self.apply_button, ready and self.pending_formula is not None),
                    (self.term_button, ready and self.term_review is not None))
        if self.pending_recording is None:
            self.retry_button.pack_forget()
        else:
            self.retry_button.pack(side="left", padx=(8, 0))
            self.retry_button.state(["!disabled" if ready else "disabled"])
        self.term_picker.configure(state="readonly" if ready else "disabled")
        self.review_picker.configure(state="readonly" if ready else "disabled")
        for button, enabled in controls:
            button.state(["!disabled" if enabled else "disabled"])
        self.editor.configure(state="normal" if self.done is None else "disabled")

    def select_mode(self, _event):
        selected = self.mode_picker.current()
        if self.done is not None or selected < 0:
            return
        mode = self.visible_modes[selected]
        if mode != self.mode or self.engine is None:
            self.load_mode(mode, self.model_paths[MODEL_BY_MODE[mode]])

    def add_pack(self):
        if self.done is not None:
            return
        folder = filedialog.askdirectory(parent=self.root, mustexist=True,
                                         title=self.t("选择解压后的语音包", "Select the extracted speech pack"))
        if not folder:
            return
        directory = Path(folder)
        for model, files in MODELS.items():
            if all((directory / name).is_file() for name in files):
                mode = self.mode
                if MODEL_BY_MODE[mode] != model:
                    mode = model if model != "sensevoice" else "auto"
                self.load_mode(mode, directory)
                return
        self.status.set(self.t("该文件夹缺少语音包文件。请选择解压后含 tokens.txt 的文件夹。",
                               "Speech pack files are missing. Choose the extracted folder with tokens.txt."))

    def load_mode(self, mode, directory, initial_file=None):
        model = MODEL_BY_MODE[mode]
        language = {"x-asr": "auto", PARAKEET_MODEL: "en"}.get(mode, mode)

        def loaded(engine):
            self.engine = engine
            self.number_engine = self.mandarin_engine = None
            self.pending_recording = None
            self.model_dir, self.model, self.language = directory, model, language
            self.model_paths[model] = directory
            self.mode = mode
            self.status.set(self.t("离线模型已就绪", "Offline model ready"))
            if initial_file is not None:
                self.open_file(initial_file)

        label = (self.t("正在校验并加载英语语音包", "Checking and loading the English speech pack")
                 if model == PARAKEET_MODEL else self.t("正在加载离线模型", "Loading the offline model"))
        self.submit(label, lambda: recognizer(directory, model, language), loaded)

    def submit(self, label, job, done):
        self.done = done
        self.status.set(label)
        self.update_controls()

        def worker():
            try:
                value = job()
            except Exception as error:
                self.results.put((False, str(error)))
            else:
                self.results.put((True, value))

        self.jobs.submit(worker)

    def poll(self):
        if self.shortcut is not None:
            self.poll_record()
            self.poll_insert()
        try:
            success, value = self.results.get_nowait()
        except Empty:
            pass
        else:
            done, self.done = self.done, None
            self.stop = None
            self.update_controls()
            if success:
                done(value)
            else:
                self.status.set(self.t("处理失败 · ", "Could not finish · ") + value)
            self.update_controls()
        self.poll_id = self.root.after(30, self.poll)

    def poll_record(self):
        from windows_insert import focused_edit

        try:
            target = self.shortcut.record_events.get_nowait()
        except Empty:
            return
        if self.stop is not None:
            if not self.stop.is_set():
                self.toggle_recording()
        elif self.done is not None or self.engine is None:
            self.status.set(self.t("请等当前操作完成，再开始录音。", "Wait for the current operation before recording."))
        elif target is None or focused_edit() != target:
            self.status.set(self.t("此光标无法用快捷键录音。请点「开始录音」。",
                                   "The shortcut is unavailable at this caret. Use Record."))
        else:
            self.toggle_recording()

    def poll_insert(self):
        from windows_insert import insert_draft

        try:
            target = self.shortcut.events.get_nowait()
        except Empty:
            return
        if self.done is not None:
            self.status.set(self.t("请等原稿就绪，再按插入快捷键。", "Wait for the draft before inserting."))
            return
        value = self.text()
        if not value.strip():
            return
        if insert_draft(target, value):
            self.status.set(self.t("已发送到编辑光标", "Sent to the editor caret"))
        else:
            self.status.set(self.t("此光标无法直接插入。请用「复制」。",
                                   "Direct insertion is unavailable here. Use Copy."))

    def text(self):
        return self.editor.get("1.0", "end-1c")

    def set_text(self, value):
        self.clear_review()
        self.editor.delete("1.0", "end")
        self.editor.insert("1.0", value)

    def alternate_recognizer(self, directory, model, language):
        key = directory, model, language
        if self.number_engine is None or self.number_engine[0] != key:
            self.number_engine = key, recognizer(*key, use_itn=False)
        return self.number_engine[1]

    def mandarin_recognizer(self, directory, *, cancelled):
        if self.mandarin_engine is not None and self.mandarin_engine[0] == directory:
            return self.mandarin_engine[1]
        engine = mandarin_review_recognizer(directory, cancelled=cancelled)
        if engine is not None:
            self.mandarin_engine = directory, engine
        return engine

    def transcribe(self, pcm, rate=RATE, *, check_speech=True):
        if check_speech and self.model == "sensevoice":
            decision = self.speech_detector.check(pcm, rate, cancelled=self.closing.is_set)
            if decision is SpeechDecision.EMPTY:
                return "", (None, None, None, None, None)
            if decision is SpeechDecision.REVIEW:
                return RecordingToReview(pcm, rate)
        raw = decode(self.engine, pcm, rate, model=self.model, language=self.language, cancelled=self.closing.is_set)
        reviews = number_review_decoders(
            self.model_dir, self.model, self.language, pcm, rate, multiplier_directory=self.number_review_dir,
            speech_review_directory=self.model_paths.get("sensevoice"), alternate_engine=self.alternate_recognizer,
        ) if raw else (None, None)
        letter = letter_review_decoder(self.model_paths.get("x-asr"), self.model, pcm, rate,
                                       alternate_engine=self.alternate_recognizer) if raw else None
        energy = energy_review_decoder(self.model_paths.get(PARAKEET_MODEL), self.model, self.language, pcm, rate,
                                       alternate_engine=self.alternate_recognizer) if raw else None
        mandarin = mandarin_review_decoder(
            self.mandarin_review_dir, self.model, self.language, pcm, rate,
            cancelled=self.closing.is_set, load_engine=self.mandarin_recognizer,
        ) if raw else None
        return raw, (*reviews, letter, energy, mandarin)

    def draft(self, transcription):
        if isinstance(transcription, RecordingToReview):
            self.pending_recording = transcription
            self.status.set(self.t("未听到清晰语音。轻声或很短时，可点「仍然识别」。",
                                   "No clear speech detected. For a quiet or short take, choose Transcribe anyway."))
            return
        raw, rehear = transcription
        if not raw.strip():
            self.status.set(self.t("这段录音中没有可识别的语音", "No speech detected"))
            return
        self.original, self.rehear = raw, rehear
        self.set_text(raw)
        self.editor.edit_reset()
        self.status.set(self.t("已显示原稿", "Raw draft ready"))

    def retry_recording(self):
        take = self.pending_recording
        if take is None or self.done is not None:
            return
        self.pending_recording = None
        self.submit(self.t("正在识别", "Transcribing"),
                    lambda: self.transcribe(take.pcm, take.rate, check_speech=False), self.draft)

    def choose_file(self):
        value = filedialog.askopenfilename(parent=self.root, filetypes=[("PCM WAV", "*.wav")])
        if value:
            self.open_file(Path(value))

    def open_file(self, path):
        self.pending_recording = None
        self.submit(self.t("正在识别文件", "Transcribing the file"),
                    lambda: self.transcribe(recording(path)), self.draft)

    def toggle_recording(self):
        if self.stop is not None:
            self.stop.set()
            self.status.set(self.t("正在识别", "Transcribing"))
            self.update_controls()
            return

        self.pending_recording = None
        stop = self.stop = Event()

        def recognize_capture():
            pcm, rate = capture(stop)
            return self.transcribe(pcm, rate)

        self.submit(self.t("正在录音 · 最长三分钟", "Recording · Up to 3 minutes"), recognize_capture, self.draft)

    def format(self):
        value = self.text()
        if not value.strip():
            return

        formula_rechecks = self.rehear[:-1] if value == self.original and self.rehear is not None else ()
        mandarin = self.rehear[-1] if formula_rechecks else None
        self.clear_review()

        def show_formatted(review):
            formatted, formulas, terms, alternate, unavailable = review
            self.set_text(formatted)
            if formulas:
                self.show_formulas(formatted, formulas)
            elif terms:
                self.show_terms(TermReview(value, formatted, terms, alternate=alternate))
            elif unavailable:
                self.status.set(self.t("已整理 · 普通话复听模型不可用", "Formatted · Mandarin review model unavailable"))
            else:
                self.status.set(self.t("已整理 · 可换回原稿", "Formatted · Restore draft to undo"))

        def format_draft():
            if self.formatter_startup is not None:
                startup, self.formatter_startup = self.formatter_startup, None
                try:
                    startup.result()
                except (OSError, CalledProcessError, TimeoutExpired):
                    # If JDK setup failed at startup, retry when the user explicitly formats.
                    pass
            formatted, formulas, terms = self.formatter.preview_choices(value, *formula_rechecks)
            if mandarin is not None and not formulas and not terms and self.formatter.can_review_mandarin(value):
                try:
                    alternate = mandarin()
                except (ImportError, OSError, RuntimeError, ValueError):
                    return formatted, (), {}, None, True
                if alternate:
                    _, choices = self.formatter.review_mandarin(value, alternate)
                    if choices:
                        return formatted, (), choices, alternate, False
            return formatted, formulas, terms, None, False

        self.submit(self.t("正在整理", "Formatting"), format_draft, show_formatted)

    def clear_review(self):
        self.pending_formula = None
        self.term_review = None
        self.review_picker.pack_forget()
        self.review_row.pack_forget()
        self.term_row.pack_forget()

    def show_formulas(self, formatted, formulas):
        self.pending_formula = (formatted, formulas)
        self.review_label.configure(text=formulas[0])
        self.review_row.pack(fill="x", before=self.actions, pady=(0, 8))
        if len(formulas) > 1:
            self.apply_button.configure(text=self.t("采用所选建议", "Apply selected suggestion"))
            choices = [self.t(f"建议 {option}", f"Suggestion {option}") for option in range(1, len(formulas) + 1)]
            self.review_picker.configure(values=choices)
            self.review_picker.current(0)
            self.review_picker.pack(side="left", before=self.review_label, padx=(0, 8))
            self.status.set(self.t("请核对预览，再采用所选建议。", "Check the preview before applying the selected suggestion."))
        else:
            self.apply_button.configure(text=self.t("采用建议", "Apply suggestion"))
            self.status.set(self.t("请核对建议稿", "Review the suggested text"))

    def select_formula(self, _event):
        index = self.review_picker.current()
        if self.pending_formula is not None and index >= 0:
            self.review_label.configure(text=self.pending_formula[1][index])

    def show_terms(self, review):
        remaining = review.remaining()
        if not remaining:
            self.status.set(self.t("已采用建议 · 可换回原稿", "Suggestion applied · Restore draft to undo"))
            return
        self.term_review = review
        options = [f"{position}. {review.suggestions[index]}" for position, index in enumerate(remaining, 1)]
        self.term_picker.configure(values=options)
        self.term_picker.current(0)
        self.term_row.pack(fill="x", before=self.actions, pady=(0, 8))
        if review.alternate is not None:
            self.term_button.configure(text=self.t("采用所选改词", "Apply selected change"))
            self.status.set(self.t("请核对复听建议，再采用所选的一条。", "Review the selected offline suggestion."))
        else:
            self.term_button.configure(text=self.t("采用此术语", "Apply term"))
            self.status.set(self.t("请核对术语，再采用所选的一条。", "Review the selected term before applying it."))

    def apply_term(self):
        review = self.term_review
        choice = self.term_picker.current()
        if review is None or choice < 0:
            return
        if self.text() != review.displayed:
            self.clear_review()
            self.status.set(self.t("文字已有改动，请重新整理。", "The text changed. Format it again to see suggestions."))
            self.update_controls()
            return
        accepted = review.accepted | {review.remaining()[choice]}

        def applied(value):
            self.set_text(value)
            self.show_terms(replace(review, displayed=value, accepted=accepted))

        def selected():
            if review.alternate is not None:
                return self.formatter.apply_mandarin(review.raw, review.alternate, accepted)
            return self.formatter.apply_terms(review.raw, accepted)

        self.submit(self.t("正在采用建议", "Applying the suggestion"), selected, applied)

    def apply_formula(self):
        if self.pending_formula is None:
            return
        before, formulas = self.pending_formula
        if self.text() != before:
            self.clear_review()
            self.status.set(self.t("文字已有改动，请重新整理。", "The text changed. Format it again to review the formula."))
        else:
            choice = self.review_picker.current() if len(formulas) > 1 else 0
            if choice < 0:
                return
            self.set_text(formulas[choice])
            self.status.set(self.t("已采用建议 · 可换回原稿", "Suggestion applied · Restore draft to undo"))
        self.update_controls()

    def restore(self):
        self.set_text(self.original)
        self.status.set(self.t("已换回原稿", "Raw draft restored"))

    def copy(self):
        value = self.text()
        if value:
            self.root.clipboard_clear()
            self.root.clipboard_append(value)
            self.status.set(self.t("已复制", "Copied"))

    def close(self):
        self.root.after_cancel(self.poll_id)
        self.closing.set()
        self.rehear = None
        self.pending_recording = None
        if self.stop is not None:
            self.stop.set()
        if self.shortcut is not None:
            self.shortcut.close()
        self.root.destroy()
        # Wait for any local work to finish before removing compiled classes.
        self.jobs.shutdown(wait=True, cancel_futures=True)
        self.formatter.close()
        self.engine = self.number_engine = self.mandarin_engine = None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model-dir", type=Path, required=True)
    parser.add_argument("--number-review-dir", type=Path, help="Optional extracted Mandarin number review model")
    parser.add_argument("--review-speech-model-dir", type=Path, help="Optional SenseVoice folder to review other models")
    parser.add_argument("--mandarin-review-dir", type=Path, help="Optional pinned offline Mandarin review model")
    parser.add_argument("--english-accuracy-dir", type=Path, help="Optional pinned Parakeet v2 English speech pack")
    parser.add_argument("--model", choices=MODELS, default="sensevoice")
    parser.add_argument("--language", choices=("auto", "zh", "en"))
    default_locale = (getlocale()[0] or "").lower()
    parser.add_argument("--ui-language", choices=("zh", "en"),
                        default="zh" if default_locale.startswith(("zh", "chinese")) else "en")
    parser.add_argument("--wav", type=Path, help="Open a 16 kHz mono PCM WAV at startup")
    parser.add_argument("--insert-shortcut", action="store_true",
                        help="Enable the insertion shortcut in supported native Windows edit controls")
    parser.add_argument("--record-shortcut", action="store_true",
                        help="Enable the shortcut to start or stop dictation from a supported Windows editor")
    parser.add_argument("--record-key", type=str.upper, default="R", metavar="KEY",
                        help="Key for the recording shortcut with Ctrl+Alt (A–Z or F1–F11)")
    parser.add_argument("--insert-key", type=str.upper, default="D", metavar="KEY",
                        help="Key for the insertion shortcut with Ctrl+Alt (A–Z or F1–F11)")
    args = parser.parse_args()
    if args.model == PARAKEET_MODEL and args.language not in (None, "en"):
        parser.error("Parakeet v2 requires English recognition.")
    language = args.language or ("en" if args.model == PARAKEET_MODEL else "auto")
    if args.insert_shortcut or args.record_shortcut:
        if sys.platform != "win32":
            parser.error("Dictation shortcuts require Windows")
        from windows_insert import SHORTCUT_KEYS

        if args.record_shortcut and args.record_key not in SHORTCUT_KEYS:
            parser.error("--record-key must be A–Z or F1–F11")
        if args.insert_shortcut and args.insert_key not in SHORTCUT_KEYS:
            parser.error("--insert-key must be A–Z or F1–F11")
        if args.record_shortcut and args.insert_shortcut and args.record_key == args.insert_key:
            parser.error("Recording and insertion need different keys")
    root = tk.Tk()
    DictationWindow(root, args.model_dir, args.model, language, args.ui_language == "zh",
                    args.wav, args.insert_shortcut, args.record_shortcut, args.number_review_dir,
                    args.review_speech_model_dir, args.mandarin_review_dir,
                    record_key=args.record_key, insert_key=args.insert_key, english_accuracy_dir=args.english_accuracy_dir)
    root.mainloop()


if __name__ == "__main__":
    main()
