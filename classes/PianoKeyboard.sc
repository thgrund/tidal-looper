PianoKeyboard {
	// Optional override for the pad grid definition (see createUI for the
	// entry format ["/ctrl name", CC number]). nil = use the built-in defaults;
	// set it before createUI, e.g. TidalLooper.gui(padDefList).
	var <>padDefs;

	// Add this to your existing adapted code
	*new {
		^super.newCopyArgs().init
	}

	/* INITIALIZATION */
	init {}

	createUI {
		| dirt, looper |
  	var window, whiteKeys, blackKeys, pads, padView, padCC;
  	var padCCPrev = IdentityDictionary.new; // last CC value per pad CC number
  	var knobView, knobs, knobCC;
  	var whiteKeyWidth = 40, whiteKeyHeight = 170;
  	var blackKeyWidth = 25, blackKeyHeight = 100;
  	var midiOut;
  	var numOctaves = 4;
  	var baseNote = -24; // C4
  	var keyStrokeOctave = 2;
  
  	var labelColor = Color.gray(0.75);
  	var labelFont = Font("Helvetica", 11);
  
  	// ---- Pad config (Akai MPK-mini style grid) ----
  	// One entry per pad: ["/ctrl name", CC number].
  	// Edit this list (and padCols) to rebind pad names and MIDI CCs; the grid
  	// gets one row per padCols pads.
  	// padDefs can be overridden by the caller (TidalLooper.gui); nil falls
  	// back to the built-in MPK-mini style default list
  	var padDefs = [
  		["1", 60], ["2", 61], ["3", 62], ["4", 63],
  		["5", 64], ["6", 65], ["7", 66], ["8", 67]
  	];
  	var padCols = 4;
  	var padSize = 64; // square pads
  	var padLabelHeight = 16; // pad name shown above the button
  	var padGap = 4;
  	var padRows = (padDefs.size / padCols).ceil;
  	var padViewWidth = (padCols * padSize) + ((padCols - 1) * padGap);
  	var padViewHeight = (padRows * (padSize + padLabelHeight)) + ((padRows - 1) * padGap);
  
  	// ---- Knob config (Potis, shown as a block to the right of the pads) ----
  	// One entry per knob: ["/ctrl name", CC number]. Knob position maps to a
  	// value of 1-127, sent as /ctrl <name> <value> on drag and on incoming CC.
  	var knobDefs = [
  		["K1", 108], ["K2", 109], ["K3", 110], ["K4", 111],
  		["K5", 112], ["K6", 113], ["K7", 114], ["K8", 115]
  	];
  	var knobCols = 4;
  	var knobSize = 64; // keep == padSize so both blocks align row-wise
  	var knobLabelHeight = 16;
  	var knobGap = 4;
  	var knobRows = (knobDefs.size / knobCols).ceil;
  	var knobViewWidth = (knobCols * knobSize) + ((knobCols - 1) * knobGap);
  	var knobViewHeight = (knobRows * (knobSize + knobLabelHeight)) + ((knobRows - 1) * knobGap);
  
  	// ---- Pad/knob appearance ----
  	var padBlockBg = Color.gray(0.16); // dark block behind pads and knobs
  	var padOffColor = Color.gray(0.32);
  	var padOnColor = Color.new(0.95, 0.45, 0.1); // MPK-style orange
  
  	// OSC target for /ctrl messages (Tidal)
  	var ctrlHost = "127.0.0.1";
  	var ctrlPort = 6010;
  	var ctrlOSC = NetAddr.new(ctrlHost, ctrlPort);
  
  
    var pulsarOSC = NetAddr("127.0.0.1", 3334);
    var neoVimOSC = NetAddr("127.0.0.1", 3335);
  
  	// shared pad hit/release, used by mouse and MIDI so both paths send the
  	// same messages: press resets the editors and tells Tidal which pad was
  	// hit, release tells it the pad went up
  	var padOn = { |name|
  		neoVimOSC.sendMsg("/neovim/reset");
  		pulsarOSC.sendMsg("/pulsar/reset");
  		ctrlOSC.sendMsg("/ctrl", "Pad", name);
  	};
  
  	var whiteNoteOrder = [0, 2, 4, 5, 7, 9, 11]; // notes in an octave for white keys
  	var blackOffsets = [1, 3, nil, 6, 8, 10, nil]; // nil = no black key after that white key
  
  	var keyboardSound = "superpiano";
  	var n = 0;
  	var orbit = 0;
  	var keyMode = "note";
  
  	// MIDI In
  	var midiDevices = Array.new;
  	var midiPopUp, midiRefreshButton, midiConnectButton, midiStatus;
  	var midiFuncs;
  
  	// Key Stroke Mapping
  	var keyToWhiteIndex = (
  		$y: 0, $x: 1, $c: 2, $v: 3, $b: 4, $n: 5, $m: 6
  	);
  
  	var keyToBlackIndex = (
  		$s: 0, $d: 1, $g: 3, $h: 4, $j: 5
  	);
  
  	// Pad triggers: letter row q..i -> P1..P8 (momentary, like the pads
  	// themselves: hit on keyDown, release on keyUp)
  	var keyToPadIndex = (
  		$q: 0, $w: 1, $e: 2, $r: 3, $t: 4, $z: 5, $u: 6, $i: 7
  	);
  
  
  	// var keyToWhiteIndex = (
  	// 	$a: 0, $s: 1, $d: 2, $f: 3, $g: 4, $h: 5, $j: 6
  	// );
  
  	// var keyToBlackIndex = (
  	// 	$w: 0, $e: 1, $t: 3, $z: 4, $u: 5
  	// );
  
  	// Colors
  	var whiteKeyPressedColor = Color.gray(0.8);
  	var blackKeyPressedColor = Color.gray(0.4);
  	var whiteKeyDefaultColor = Color.white;
  	var blackKeyDefaultColor = Color.black;
  
  	// Highlight key press
  	var highlightKey = { |button, isWhite|
  		button.states = [["", (isWhite.if(whiteKeyPressedColor, blackKeyPressedColor)), (isWhite.if(whiteKeyPressedColor, blackKeyPressedColor))]];
  	};
  
  	// Reset key appearance
  	var resetKey = { |button, isWhite|
  		button.states = [["", (isWhite.if(whiteKeyDefaultColor, blackKeyDefaultColor)), (isWhite.if(whiteKeyDefaultColor, blackKeyDefaultColor))]];
  	};
  
  	// We'll track pressed keys to simulate keyup later
  	var downKeys = IdentityDictionary.new;
  	// pressed pad chars (q..i), separate from downKeys so the piano keyUp
  	// logic (killHeldNote on a note) never sees pad entries
  	var downPads = IdentityDictionary.new;
  
  	var pianoView = CompositeView(window, Rect(0, 0, 200, whiteKeyHeight)).fixedWidth_(whiteKeyWidth * 7 * numOctaves).background_(Color.grey.alpha_(0.3));
  	var rightColWidth = 260; // MIDI and playback tile share this right column
  	var midiView = CompositeView(window, Rect(0, 0, 50, padViewHeight)).fixedWidth_(rightColWidth).fixedHeight_(padViewHeight).background_(Color.grey.alpha_(0.8));
  	var recording = false; // toggled with the "l" key (replaces the removed Record button)
  
  	// ---- Sample / waveform panel (shows the audio of the active sample) ----
  	// widths chosen so pads + knobs + sample + quantize + gaps end flush
  	// with the piano keys (whiteKeyWidth * 7 * numOctaves)
  	var sampleView, sampleViewWidth = 352;
  	var sampleBankPop, sampleNumBox, sampleRescan, sampleInfo, waveView;
  	var selectedBank, selectedBuffer, refreshBanks, updateSample;
  	var soundField, keyModePop, orbitPop; // playback tile controls
  	var waveData; // FloatArray of interleaved frames, shown in the preview
  	var waveDataOrig, waveDataOrigBuf; // pristine data of the selection, quantize source
  	var waveChannels = 1;
  	var waveBg = Color.gray(0.09);
  	var waveBlue = Color.new(0.35, 0.62, 0.95); // mock-style blue waveform
  	var waveGridColor = Color.gray(0.4);
  
  	// ---- Quantize panel (fixes timing issues of live recordings in the buffer) ----
  	var soundView;
  	var quantView, quantViewWidth = 220;
  	var quantOnButton, quantGridPop, quantModePop, quantSwingSlider, quantSwingLabel, quantOffsetBox;
  	var quantizeData, applyQuant, scheduleQuant, writeToServer, storeQuant, restoreQuant;
  	var quantStore = IdentityDictionary.new;        // buffer -> stored quantize settings
  	var quantGrids = [4, 8, 16, 32]; // popup item index -> grid denominator
  	var quantModes = ["straight"];   // future quantize modes go here
  	var quantPending = false;
  	var writeToServerGen = 0;
  	var waveDataOrigCache = IdentityDictionary.new; // buffer -> pristine data
  	var quantEdited = IdentityDictionary.new;       // buffers currently written quantized
  
  	// Held notes: dirt sounds get a unique sample id + per-note cut group so a
  	// noteOff can release exactly that note's dirt_gate early (same mechanism as
  	// Tidal's "cut"). VST instruments (TidalVST) are persistent synths driven by
  	// MIDI notes, so held VST notes stay on until the release sends the noteOff.
  	// ~tidalvst is read fresh on every note: re-evaluating startup.scd creates a
  	// new TidalVST instance and frees the old synths, so a captured reference
  	// would point at dead nodes.
  	var heldNotes = IdentityDictionary.new;
  	var holdCounter = 0;
  	// dead-node recovery for persistent VST synths (Cmd-period / reboot frees
  	// them; TidalVST never re-creates): per-name recovery guard and queued notes
  	var vstRecovering = Set.new;
  	var vstPendingNotes = IdentityDictionary.new;
  	// plugin path per instrument, snapshotted on each successful note: the
  	// controller clears its own info when the node dies, so it must be stored
  	// ahead of time
  	var vstPaths = IdentityDictionary.new;
  	// Remote.scd auto-suspends persistent VST synths (a task runs them false
  	// after each note's delta). Our held notes must re-arm that task like Tidal
  	// does (receiveEvent) and keep it re-armed while held, or the synth gets
  	// paused under us.
  	var vstHeldCounts = IdentityDictionary.new;
  	var vstHeartbeatActive = IdentityDictionary.new;
  	// small cut values: large ones trigger latency warnings in cutAllCuts
  	var noteCut = { |note| (note % 128) + 1 };
  
  	var vstInstrument = {
  		if (~tidalvst.notNil, {
  			~tidalvst.instruments.at(keyboardSound.asSymbol)
  		}, {
  			nil
  		});
  	};
  
  	// recreate a dead persistent VST synth: reopen the plugin (path from the
  	// registry, snapshotted while the node was alive), reload the last preset
  	// that TidalVST knows about, swap into ~tidalvst so Tidal uses it too, run
  	// it, then start queued held notes
  	var vstRecover = { |name, outBus|
  		var path = vstPaths[name];
  		if (path.notNil, {
  			var preset = ~tidalvst !? { ~tidalvst.activePreset.at(name) };
  			var presetFile = preset !? { ~tidalvst.presetPath ++ "instruments/" ++ name ++ "/" ++ preset ++ ".vstpreset" };
  			var synth = Synth.newPaused("vst_instrument", [id: name, bypass: 0], 1);
  			var ctrl = VSTPluginController(synth);
  			synth.register;
  			ctrl.open(path, editor: false, action: { |c, ok|
  				vstRecovering.remove(name);
  				if (ok, {
  					~tidalvst.synths[name] = synth;
  					~tidalvst.instruments[name] = ctrl;
  					c.synth.set(\out, outBus);
  					c.synth.run(true);
  					if (presetFile.notNil, { c.readProgram(presetFile) });
  					"looperGui: recreated VST '%'".format(name).postln;
  					// small delay so the program load lands before the notes
  					SystemClock.sched(0.5, {
  						vstPendingNotes[name] !? { |notes|
  							notes.do { |n| c.midi.noteOn(0, n, 40) };
  						};
  						vstPendingNotes.removeAt(name);
  					});
  				}, {
  					"looperGui: reopening VST '%' failed".format(name).postln;
  				});
  			});
  			ctrl
  		}, {
  			vstRecovering.remove(name);
  			"looperGui: no stored plugin path for '%' (no GUI note since startup); re-evaluate startup.scd once to restore it".format(name).postln;
  			nil
  		})
  	};
  
  	// while notes are held on an instrument, re-arm the auto-suspend task every
  	// second (it pauses the synth delta+0.1 s after the last trigger)
  	var startHeartbeat = { |key|
  		if ((vstHeartbeatActive[key] ?? false).not, {
  			vstHeartbeatActive[key] = true;
  			{
  				while { (vstHeldCounts[key] ?? 0) > 0 } {
  					~tidalvst !? { |t| t.receiveEvent !? { |fn| fn.value(t, key, 100, (delta: 2, orbit: orbit)) } };
  					1.wait;
  				};
  				vstHeartbeatActive[key] = false;
  			}.fork(AppClock);
  		});
  	};
  
  	var dirtEvent = { |note, vel, hold|
  		var ev = (type:\dirt, dirt: dirt, s: keyboardSound.asSymbol, orbit: orbit);
  		var vst = if (hold == true) { vstInstrument.value } { nil };
  
  		if (vst.notNil, {
  			// route the persistent VST synth into this orbit and keep the MIDI
  			// note on until killHeldNote sends the noteOff (bypasses TidalVST's
  			// triggerFunc, which schedules a fixed-length noteOff)
  			var isEffect = ~tidalvst.enabledEffectSynths.includes(keyboardSound.asSymbol);
  			var midiNote = note.asInteger;
  			if (midiNote < -60 or: { midiNote > 67 }, {
  				"looperGui: note % out of range for VST '%', skipped".format(midiNote, keyboardSound).postln;
  			}, {
  				var key = keyboardSound.asSymbol;
  				var outBus = if (isEffect, { dirt.orbits[orbit].synthBus }, { dirt.orbits[orbit].dryBus });
  				// VST audio goes to the orbit's dryBus, which only dirt_monitor
  				// passes to the output; the global-effect chain is created paused
  				// and only dirt events resume it (e.g. after Cmd-period), so
  				// resume it here too or VST notes stay silent
  				dirt.orbits[orbit].globalEffects.do { |x| x.set(()) };
  				vst.synth.set(\out, outBus);
  				vst.synth.run(true); // TidalVST creates these synths newPaused and never resumes them
  				// a dead node frees the controller, which clears its own info
  				// (VSTPluginController.prFree); isRunning is read asynchronously
  				// and cannot be used here
  				if (vstPaths[key].notNil and: { vst.info.isNil }, {
  					// dead node (Cmd-period / reboot): recreate the persistent synth
  					// once, reopen the plugin, reload the preset and swap into
  					// ~tidalvst so Tidal uses it too; queue the note until loaded
  					"looperGui: VST '%' node dead (info cleared), recovering".format(keyboardSound).postln;
  					if (vstRecovering.includes(key).not, {
  						vstRecovering.add(key);
  						vstRecover.value(key, outBus);
  					});
  					vstPendingNotes[key] = (vstPendingNotes[key] ?? IdentitySet.new).add((midiNote + 60).asInteger);
  					heldNotes[note] = [\vst, key, (midiNote + 60).asInteger];
  					vstHeldCounts[key] = (vstHeldCounts[key] ?? 0) + 1;
  					startHeartbeat.value(key);
  				}, {
  					var callReceiveEvent = {
  						~tidalvst !? { |t| t.receiveEvent !? { |fn| fn.value(t, key, (vel ?? 100).asInteger, (delta: 2, orbit: orbit)) } };
  					};
  					var pluginNote = (midiNote + 60).asInteger; // user offset: controller note = plugin note - 60
  					if (vst.info.notNil, { vstPaths[key] = vst.info.key });
  					callReceiveEvent.value; // Remote.scd: run(true) + re-arms the auto-suspend task, same as Tidal
  					vst.midi.noteOn(0, pluginNote, ((vel ?? 100) * 0.4).asInteger); // 0.4 ~ Tidal's default amp -> same loudness
  					"looperGui: vst '%' note % -> node %".format(keyboardSound, pluginNote, vst.synth.nodeID).postln;
  					heldNotes[note] = [\vst, key, pluginNote];
  					vstHeldCounts[key] = (vstHeldCounts[key] ?? 0) + 1;
  					startHeartbeat.value(key);
  				});
  			});
  		}, {
  			ev[keyMode.asSymbol] = note;
  
  			if (keyMode == "note", { ev[\n] = n});
  			if (vel.notNil, { ev[\gain] = (vel / 127).sqrt }); // amp ~ (vel/127)^2, keeps soft notes audible
  			if (hold == true, {
  				var hash = holdCounter = holdCounter + 1;
  				heldNotes[note] = [\dirt, hash]; // array, not event: ev.hash would call Object:hash, not our key
  				ev[\hash] = hash;
  				ev[\cut] = noteCut.value(note);
  				ev[\sustain] = 10; // outlasts any held key; noteOff releases early (keeps attack fast)
  				ev[\fadeTime] = 0.15; // smooth release when the note is cut at noteOff
  			});
  
  			ev.play;
  		});
  	};
  
  	// MIDI note -> piano key ([guiIndex, isWhite]), nil when out of range
  	var noteToKey = { |note|
  		var rel = note - baseNote;
  		var oct = (rel div: 12);
  		var pc = rel % 12;
  		var wIdx = whiteNoteOrder.indexOf(pc);
  		var bIdx = blackOffsets.indexOf(pc);
  		if (wIdx.notNil, {
  			[(oct * 7) + wIdx, true]
  		}, {
  			if (bIdx.notNil, { [(oct * 7) + bIdx, false] }, { nil })
  		});
  	};
  
  	// release the held instance of a note:
  	// - dirt sounds: find the flotsam entry registered for its hash (cut != 0)
  	//   and release its dirt_gate over the gate's fadeTime
  	// - VST instruments: send the MIDI noteOff directly
  	var killHeldNote = { |note|
  		var held = heldNotes[note]; // [kind, payload]
  		if (held.notNil, {
  			if (held[0] == \vst, {
  				var name = held[1];
  				var pluginNote = held[2];
  				var pending = vstPendingNotes[name];
  				if (pending.notNil and: { pending.includes(pluginNote) }, {
  					pending.remove(pluginNote); // note never started, will be skipped
  				}, {
  					var ctrl = ~tidalvst !? { ~tidalvst.instruments.at(name) };
  					if (ctrl.notNil and: { pluginNote >= 0 and: { pluginNote <= 127 } }, {
  						ctrl.midi.noteOff(0, pluginNote, 0);
  					});
  				});
  				vstHeldCounts[name] = ((vstHeldCounts[name] ?? 1) - 1).max(0);
  			}, {
  				var hash = held[1];
  				var doomed = List.new;
  				dirt.flotsam.keysValuesDo { |key, f|
  					if (f.hash == hash, { doomed.add(key) });
  				};
  				doomed.do { |key|
  					var f = dirt.flotsam[key];
  					f.orbit.server.sendMsg("/n_set", f.nodeID, "cut_gate", 0);
  				};
  			});
  			heldNotes.removeAt(note);
  		});
  	};
  
  	var midiNoteOn = { |note, vel|
  		var key = noteToKey.value(note);
  		dirtEvent.value(note, vel, true);
  		if (key.notNil, {
  			var idx = key[0];
  			{
  				if (key[1], {
  					if (idx < whiteKeys.size, {
  						whiteKeys[idx].valueAction = 1;
  						highlightKey.value(whiteKeys[idx], true);
  					});
  				}, {
  					if (idx < blackKeys.size and: { blackKeys[idx].notNil }, {
  						blackKeys[idx].valueAction = 1;
  						highlightKey.value(blackKeys[idx], false);
  					});
  				});
  			}.defer;
  		});
  	};
  
  	var midiNoteOff = { |note|
  		var key = noteToKey.value(note);
  		killHeldNote.value(note);
  		if (key.notNil, {
  			var idx = key[0];
  			{
  				if (key[1], {
  					if (idx < whiteKeys.size, {
  						whiteKeys[idx].valueAction = 0;
  						resetKey.value(whiteKeys[idx], true);
  					});
  				}, {
  					if (idx < blackKeys.size and: { blackKeys[idx].notNil }, {
  						blackKeys[idx].valueAction = 0;
  						resetKey.value(blackKeys[idx], false);
  					});
  				});
  			}.defer;
  		});
  	};
  
  	var disconnectMidi = {
  		midiFuncs.do { |f| f.free };
  		midiFuncs = List.new;
  	};
  
  	var connectMidi = {
  		var sel = midiPopUp.value - 1; // 0 = "-"
  
  		disconnectMidi.value;
  
  		if (sel >= 0 and: { sel < midiDevices.size }, {
  			var src = midiDevices[sel];
  			midiFuncs = List[
  				MIDIFunc.noteOn({ |val, num, chan, uid| midiNoteOn.value(num - 60, 120) }, nil, nil, src.uid),
  				MIDIFunc.noteOff({ |val, num, chan, uid| midiNoteOff.value(num - 60) }, nil, nil, src.uid),
  				// pads & knobs: CC number -> pad toggle / knob value (see padDefs/knobDefs)
  				MIDIFunc.cc({ |val, num, chan, uid| padCC.value(num, val); knobCC.value(num, val) }, nil, nil, src.uid)
  			];
  			{ midiStatus.string = "MIDI: " ++ src.device; }.defer;
  		}, {
  			{ midiStatus.string = "MIDI: not connected"; }.defer;
  		});
  	};
  
  	var refreshMidiDevices = {
  		var oldSel = midiPopUp.value ? 0;
  		if (MIDIClient.initialized.not, { MIDIClient.init; MIDIIn.connectAll; });
  		midiDevices = MIDIClient.sources;
  		midiPopUp.items = ["-"] ++ midiDevices.collect { |src| src.device ++ " (" ++ src.name ++ ")" };
  		midiPopUp.value = if (oldSel < midiPopUp.items.size, { oldSel }, { 0 });
  	};
  
  	midiPopUp = PopUpMenu.new;
  	midiRefreshButton = Button.new.states_([["Refresh"]]).fixedWidth_(60).action_({ refreshMidiDevices.value; });
  	midiConnectButton = Button.new.states_([["Connect"]]).action_({ connectMidi.value; });
  	midiStatus = StaticText.new.string_("MIDI: not connected");
  
  	// MIDI section: popup + Refresh/Connect, separated from the sound controls
  	midiView.layout_(
  		VLayout(
  			HLayout(StaticText.new.string_("MIDI In").fixedWidth_(50), midiPopUp, midiRefreshButton),
  			midiConnectButton,
  			midiStatus
  		)
  	);
  
  	refreshMidiDevices.value;
  
  	// Pad grid above the piano keys (MPK-mini style); pad names sit above the
  	// buttons and rows are flipped so the first displayed row starts with the
  	// higher-numbered pads
  	padView = CompositeView(window, Rect(0, 0, 200, padViewHeight))
  		.fixedWidth_(padViewWidth)
  		.fixedHeight_(padViewHeight)
  		.background_(padBlockBg);
  
  	pads = Array.fill(padDefs.size, { |i|
  		var def = padDefs[i];
  		var col = i % padCols;
  		var row = ((padRows - 1) - (i div: padCols)); // row-wise flip: top row = pad5..
  		var x = col * (padSize + padGap);
  		var y = row * (padSize + padLabelHeight + padGap);
  		StaticText(padView, Rect(x, y, padSize, padLabelHeight))
  			.string_(def[0])
  			.font_(labelFont)
  			.stringColor_(labelColor)
  			.align_(\center);
  		// momentary pad: "Pad" hit on press, 0 on release (mouse and MIDI).
  		// Single state + color swap (same pattern as the piano keys) so
  		// down/up drives the visual without toggle semantics
  		Button(padView, Rect(x, y + padLabelHeight, padSize, padSize))
  			.states_([["", Color.white, padOffColor]])
  			.mouseDownAction_({ |btn|
  				btn.states = [["", Color.white, padOnColor]];
  				padOn.value(def[0]);
  			})
  			.mouseUpAction_({ |btn|
  				btn.states = [["", Color.white, padOffColor]];
  			});
  	});
  
  	// MIDI CC -> pad: momentary like a mouse press. CC >= 64 counts as
  	// pressed (a real pad sends 127 on press, 0 on release); send the same
  	// "Pad" hit/release messages as the mouse and mirror the visual state.
  	// Acts only on an edge change so repeated values don't resend.
  	padCC = { |ccNum, ccVal|
  		var idx = padDefs.detectIndex({ |def| def[1] == ccNum });
  		var prev = padCCPrev[ccNum] ?? 0;
  		padCCPrev[ccNum] = ccVal;
  		if (idx.notNil and: { (prev < 64) != (ccVal < 64) }, {
  			var on = ccVal >= 64;
  			{
  				pads[idx].states = [["", Color.white, on.if(padOnColor, padOffColor)]];
  				if (on, { padOn.value(padDefs[idx][0]) });
  			}.defer;
  		});
  	};
  
  	// Knob block right of the pads: same mechanism as the pads, but the knob
  	// position (0-1) is sent directly as a float, so /ctrl values run 0..1
  	knobView = CompositeView(window, Rect(0, 0, 100, knobViewHeight))
  		.fixedWidth_(knobViewWidth)
  		.fixedHeight_(knobViewHeight)
  		.background_(padBlockBg);
  
  	knobs = Array.fill(knobDefs.size, { |i|
  		var def = knobDefs[i];
  		var col = i % knobCols;
  		var row = (i div: knobCols);
  		var x = col * (knobSize + knobGap);
  		var y = row * (knobSize + knobLabelHeight + knobGap);
  		StaticText(knobView, Rect(x, y, knobSize, knobLabelHeight))
  			.string_(def[0])
  			.font_(labelFont)
  			.stringColor_(labelColor)
  			.align_(\center);
  		Knob(knobView, Rect(x, y + knobLabelHeight, knobSize, knobSize))
  			.value_(0)
  			.color_([padOffColor, padOnColor, padBlockBg, labelColor])
  			.action_({ |k| ctrlOSC.sendMsg("/ctrl", def[0], k.value); });
  	});
  
  	// MIDI CC -> knob: set the knob position (0-127 -> 0-1); valueAction
  	// triggers the action above, which sends the /ctrl message
  	knobCC = { |ccNum, ccVal|
  		var idx = knobDefs.detectIndex({ |def| def[1] == ccNum });
  		if (idx.notNil, {
  			{ knobs[idx].valueAction = ccVal / 127 }.defer;
  		});
  	};
  
  	// ---- Sample / waveform panel (shows the audio of the active sample) ----
  	// Pick the sample bank (every buffer bank SuperDirt knows, including the
  	// looper bank) and the buffer position n; the waveform is drawn from the
  	// buffer data, the info line shows file name (or "(buffer)" for freshly
  	// recorded loops) and duration.
  	selectedBank = { sampleBankPop.items[sampleBankPop.value ? 0].asSymbol };
  	selectedBuffer = {
  		(dirt.soundLibrary.buffers[selectedBank.value] ?? [])[sampleNumBox.value.asInteger]
  	};
  
  	// rebuild the bank list; the looper bank is always offered, even before
  	// its first recording created a buffer for it. NOTE: any/index with ==
  	// instead of includes/indexOf, whose primitives compare by identity and
  	// fail for Strings.
  	refreshBanks = { |selectBank|
  		var banks = dirt.soundLibrary.buffers.keys.asArray.sort.collect(_.asString);
  		if (banks.any { |b| b == looper.lname }.not, { banks = (banks ++ [looper.lname.asString]).sort });
  		sampleBankPop.items = banks;
  		selectBank !? {
  			var idx = banks.detectIndex { |b| b == selectBank.asString };
  			if (idx.notNil, { sampleBankPop.value = idx }); // detectIndex is 0-based, like the popup value
  		};
  	};
  
  	// (re)load the waveform for the current selection; missing/empty buffers
  	// clear the view and the info line; the quantize settings of the selected
  	// sample (or the defaults) are restored into the quantize panel
  	updateSample = {
  		var buf = selectedBuffer.value;
  		restoreQuant.value(buf);
  		if (buf.isNil, {
  			sampleInfo.string = "no sample";
  			waveData = nil;
  			waveDataOrig = nil;
  			waveDataOrigBuf = nil;
  			waveView.refresh;
  		}, {
  			var sr = if (buf.sampleRate > 0, { buf.sampleRate }, { dirt.server.sampleRate });
  			var file = buf.path !? { PathName(buf.path).fileName } ?? { "(buffer)" };
  			sampleInfo.string = format("% (%)", file, sampleNumBox.value.asInteger) ++ " | " ++ (buf.numFrames / sr).round(0.1).asString ++ "s";
  			if (buf.numFrames == 0, {
  				waveData = nil;
  				waveDataOrig = nil;
  				waveDataOrigBuf = nil;
  				waveView.refresh;
  			}, {
  				waveChannels = (buf.numChannels ?? 1).max(1);
  				if (waveDataOrigCache[buf].notNil, {
  					// known buffer: never read edited server data back as pristine
  					waveDataOrigBuf = buf;
  					waveDataOrig = waveDataOrigCache[buf];
  					applyQuant.value;
  				}, {
  					buf.loadToFloatArray(0, -1, { |fa|
  						// ignore stale replies from a selection that already changed
  						defer({ if (buf === selectedBuffer.value, {
  							waveDataOrigCache[buf] = fa;
  							waveDataOrigBuf = buf;
  							waveDataOrig = fa;
  							waveData = fa;
  							waveView.refresh;
  							applyQuant.value;
  						}); });
  					});
  					waveView.refresh; // clear the stale drawing until data arrives
  				});
  			});
  		});
  	};
  
  	sampleBankPop = PopUpMenu.new.action_({ |pop|
  		// new bank: clamp n to the bank size and redraw
  		var size = (dirt.soundLibrary.buffers[selectedBank.value] ?? []).size;
  		if (sampleNumBox.value >= size, { sampleNumBox.value = (size - 1).max(0) });
  		n = sampleNumBox.value.asInteger.max(0);
  		updateSample.value;
  	});
  	sampleNumBox = NumberBox.new.value_(0).scroll_step_(1).align_(\center).fixedWidth_(36).action_({ |nb|
  		var nv = nb.value.asInteger.max(0);
  		if (nb.value != nv, { nb.value = nv });
  		n = nv; // doubles as the playback "Bank (n)" of the former sound section
  		updateSample.value;
  	});
  	sampleRescan = Button.new.states_([["Rescan"]]).fixedWidth_(56).action_({
  		var cur = selectedBank.value;
  		refreshBanks.value(cur);
  		updateSample.value;
  	});
  	sampleInfo = StaticText.new.font_(labelFont).stringColor_(labelColor);
  
  	// waveform: min/max envelope per pixel column, one row per channel, with
  	// the quantize grid drawn as vertical lines
  	waveView = UserView.new.background_(waveBg).drawFunc_({
  		var w = waveView.bounds.width, h = waveView.bounds.height;
  		if (waveData.notNil and: { waveData.size > 0 }, {
  			var g = quantGrids[quantGridPop.value ? 0];
  			var frames = (waveData.size / waveChannels).asInteger;
  			var cols = w.asInteger.max(1);
  			var rowH = h / waveChannels;
  			Pen.fillColor = waveBlue;
  			cols.do { |x|
  				var f0 = (x / cols * frames).asInteger;
  				var f1 = ((x + 1) / cols * frames).asInteger.max(f0 + 1);
  				waveChannels.do { |ch|
  					var min = 1.0, max = -1.0;
  					(f0 .. (f1 - 1)).do { |f|
  						var v = waveData[f * waveChannels + ch];
  						if (v < min, { min = v });
  						if (v > max, { max = v });
  					};
  					Pen.fillRect(Rect(x, ch * rowH + (1 - max) / 2 * rowH, 1, ((max - min) / 2 * rowH).max(1)));
  				};
  			};
  			// grid boundaries of the buffer length (reference lines, shown always)
  			Pen.strokeColor = waveGridColor;
  			g.do { |k|
  				if (k > 0, {
  					var x = (k / g * w).round;
  					Pen.line(x @ 0, x @ h);
  				});
  			};
  			Pen.stroke;
  		});
  	});
  
  	sampleView = CompositeView(window, Rect(0, 0, sampleViewWidth, padViewHeight))
  		.fixedWidth_(sampleViewWidth)
  		.fixedHeight_(padViewHeight)
  		.background_(padBlockBg);
  	sampleView.layout_(
  		VLayout(
  			HLayout(StaticText.new.string_("Sample")
          .stringColor_(labelColor)
          .font_(labelFont)
          .fixedWidth_(44), sampleBankPop, sampleNumBox, sampleRescan),
  			waveView,
  			sampleInfo
  		).spacing_(padGap)
  	);
  
  	// ---- Quantize panel: fixes timing issues of live recordings ----
  	// The settings are applied directly to the selected buffer: the timing
  	// offset shifts the recording (positive ms = later), the swing delays
  	// the audio of every odd grid cell (overlap-add) and the grid is a
  	// fraction of the buffer length. The pristine recording is cached per
  	// buffer; switching the toggle off (or zeroing the settings) restores it.
  	quantOnButton = Button.new.states_([["Off", Color.white, padOffColor], ["On", Color.black, Color.new(0.25, 0.5, 0.95)]]).action_({ storeQuant.value; applyQuant.value; });
  	quantGridPop = PopUpMenu.new.items_(["1/4", "1/8", "1/16", "1/32"]).action_({ storeQuant.value; scheduleQuant.value; });
  	quantModePop = PopUpMenu.new.items_(quantModes).action_({ scheduleQuant.value; }); // only "straight" so far
  	quantSwingLabel = StaticText.new.string_("0%").fixedWidth_(32);
  	quantSwingSlider = Slider.new.orientation_(\horizontal).action_({ |s|
  		quantSwingLabel.string = (s.value * 100).asInteger.asString ++ "%";
  		storeQuant.value;
  		scheduleQuant.value;
  	});
  	quantOffsetBox = NumberBox.new.value_(0).align_(\center).scroll_step_(1).action_({ |nb|
  		var v = nb.value.asInteger.clip(-1000, 1000);
  		if (nb.value != v, { nb.value = v });
  		storeQuant.value;
  		scheduleQuant.value;
  	});
  
  	// build the quantized variant of the pristine selection data:
  	// 1. timing offset -> circular shift in whole frames (channels stay aligned)
  	// 2. swing -> the audio of every odd grid cell is delayed by
  	//    swing * cellLength, overlap-added into the following region
  	quantizeData = {
  		var buf = selectedBuffer.value;
  		var orig = waveDataOrig;
  		var ch = waveChannels.max(1);
  		var frames = (orig.size / ch).asInteger;
  		var sr = if (buf.sampleRate > 0, { buf.sampleRate }, { dirt.server.sampleRate });
  		var off = ((quantOffsetBox.value ? 0) / 1000 * sr).round.asInteger * ch;
  		var g = quantGrids[quantGridPop.value ? 0];
  		var swing = quantSwingSlider.value ? 0;
  		var base, data;
  
  		if (off == 0, {
  			base = orig;
  		}, {
  			var mag = off.abs % orig.size;
  			if (off < 0, { mag = orig.size - mag });
  			if (mag == orig.size, { mag = 0 });
  			base = FloatArray.newClear(orig.size);
  			orig.size.do { |i| base[i] = orig[(i - mag + orig.size) % orig.size] };
  		});
  
  		data = base.copy;
  		if (swing > 0, {
  			var cell = (frames / g).asInteger;
  			var d = (swing * cell).round.asInteger;
  			if (cell > 0 and: { d > 0 }, {
  				g.do { |i|
  					if (i.odd, {
  						var start = i * cell;
  						var len = ((i + 1) * cell).min(frames) - start;
  						(0 .. len - 1).do { |f|
  							ch.do { |c| data[(start + f) * ch + c] = 0 };
  						};
  						(0 .. len - 1).do { |j|
  							var dst = ((start + j + d) % frames) * ch;
  							ch.do { |c| data[dst + c] = data[dst + c] + base[(start + j) * ch + c] };
  						};
  					});
  				};
  			});
  		});
  		data
  	};
  
  	// stream the edited data back into the server buffer (/b_setn chunks;
  	// 1626 values max per packet under UDP, each acknowledged before the
  	// next). listSendMsg is used because sendMsg drops the sample values of
  	// a spread FloatArray. A generation counter stops superseded writes.
  	writeToServer = { |buf, fa|
  		writeToServerGen = writeToServerGen + 1;
  		Routine {
  			var gen = writeToServerGen;
  			var i = 0;
  			while ({ i < fa.size and: { gen == writeToServerGen } }, {
  				var len = (fa.size - i).min(1626);
  				buf.server.listSendMsg(["/b_setn", buf.bufnum, i, len] ++ fa.copyRange(i, i + len - 1));
  				i = i + len;
  				buf.server.sync;
  			});
  		}.play(AppClock);
  	};
  
  	// apply the quantize settings to the selected buffer: the edited data is
  	// written back to the server buffer and shown in the preview; the
  	// pristine data is restored when the toggle is off or settings are zeroed
  	applyQuant = {
  		var buf = selectedBuffer.value;
  		var swing = quantSwingSlider.value ? 0;
  		var off = quantOffsetBox.value ? 0;
  		if (buf.notNil and: { buf === waveDataOrigBuf and: { waveDataOrig.notNil } }, {
  			if (quantOnButton.value == 1 and: { swing > 0 or: { off != 0 } }, {
  				waveData = quantizeData.value;
  				quantEdited[buf] = true;
  				writeToServer.value(buf, waveData);
  			}, {
  				if (quantEdited[buf] ?? false, {
  					quantEdited.removeAt(buf);
  					writeToServer.value(buf, waveDataOrig);
  				});
  				waveData = waveDataOrig;
  			});
  			waveView.refresh;
  		});
  	};
  
  	// coalesce rapid changes (slider drags, number box scroll) into one apply
  	scheduleQuant = {
  		if (quantPending.not, {
  			quantPending = true;
  			AppClock.sched(0.15, { quantPending = false; applyQuant.value; });
  		});
  	};
  
  	// remember the widget state as the quantize settings of the current sample
  	storeQuant = {
  		selectedBuffer.value !? { |buf|
  			quantStore[buf] = (
  				on: quantOnButton.value == 1,
  				grid: quantGridPop.value ? 0,
  				swing: quantSwingSlider.value ? 0,
  				offset: quantOffsetBox.value ? 0
  			);
  		};
  	};
  
  	// load the stored quantize settings of a sample into the widgets; samples
  	// without stored settings get the defaults (off, 1/4, 0 %, 0 ms)
  	restoreQuant = { |buf|
  		var s = buf !? { quantStore[buf] };
  		if (s.notNil, {
  			quantOnButton.value = if (s.on, { 1 }, { 0 });
  			quantGridPop.value = s.grid;
  			quantSwingSlider.value = s.swing;
  			quantSwingLabel.string = (s.swing * 100).asInteger.asString ++ "%";
  			quantOffsetBox.value = s.offset;
  		}, {
  			quantOnButton.value = 0;
  			quantGridPop.value = 0;
  			quantSwingSlider.value = 0;
  			quantSwingLabel.string = "0%";
  			quantOffsetBox.value = 0;
  		});
  	};
  
  	quantView = CompositeView(window, Rect(0, 0, quantViewWidth, padViewHeight))
  		.fixedWidth_(quantViewWidth)
  		.fixedHeight_(padViewHeight)
  		.background_(padBlockBg);
  	quantView.layout_(
  		VLayout(
  			HLayout(StaticText.new.string_("Quantize").stringColor_(labelColor).font_(labelFont).fixedWidth_(52), quantOnButton),
  			HLayout(StaticText.new.string_("Grid").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), quantGridPop),
  			HLayout(StaticText.new.string_("Mode").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), quantModePop),
  			HLayout(StaticText.new.string_("Swing").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), quantSwingSlider, quantSwingLabel),
  			HLayout(StaticText.new.string_("Offset").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), quantOffsetBox, StaticText.new.string_("ms").fixedWidth_(16))
  		).spacing_(padGap)
  	);
  
  	// ---- Playback tile (right of the keys, below the MIDI section) ----
  	soundField = TextField.new.string_(keyboardSound.asString).keyUpAction_({ |f| keyboardSound = f.value; });
  	keyModePop = PopUpMenu.new.items_([ "Pitch (note)", "Sample bank (n)" ]).action_({ |m| keyMode = if (m.value == 0, { "note" }, { "n" }); });
  	orbitPop = PopUpMenu.new.items_(Array.fill(dirt.orbits.size, { |i| i })).action_({ |m| orbit = m.value; });
  
  	soundView = CompositeView(window, Rect(0, 0, rightColWidth, padViewHeight))
  		.fixedWidth_(rightColWidth)
  		.fixedHeight_(padViewHeight)
  		.background_(padBlockBg);
  	soundView.layout_(
  		VLayout(
  			HLayout(StaticText.new.string_("Sound").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), soundField),
  			HLayout(StaticText.new.string_("Mode").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), keyModePop),
  			HLayout(StaticText.new.string_("Orbit").stringColor_(labelColor).font_(labelFont).fixedWidth_(36), orbitPop),
  		).spacing_(padGap)
  	);
  
  	refreshBanks.value(looper.lname);
  	updateSample.value;
  
  
  //ListView
  //TextView
  
  //window = Window("Piano GUI", Rect(100, 100, whiteKeyWidth * 7 * numOctaves, whiteKeyHeight)).front;
  
  	// the left top-row group (pads + knobs + sample + quantize + gaps) ends
  	// flush with the piano keys; MIDI and the playback tile form the right
  	// column (MIDI on top, playback below)
  	window = Window("Piano GUI", Rect(100, 100, (whiteKeyWidth * 7 * numOctaves) + padGap + rightColWidth, whiteKeyHeight + 22 + padViewHeight)).front;
  	window.background_(padBlockBg); // same color as the pad/knob blocks
  
  	window.layout_(VLayout(
  		HLayout(padView, knobView, sampleView, quantView, midiView).spacing_(padGap).margins_(0),
  		HLayout(pianoView, soundView).spacing_(padGap).margins_(0)
  	).spacing_(padGap).margins_(0)
  	);
  
  // Key Strokes
  	window.view.keyDownAction = { |view, char, modifiers, unicode, keycode|
  		var whiteIndex = keyToWhiteIndex[char];
  		var blackIndex = keyToBlackIndex[char];
  		var octaveOffset = keyStrokeOctave;
  		var keystrokeBaseNote = baseNote + (octaveOffset * 12);
  	  var padIndex = keyToPadIndex[char];
  
  	  if (padIndex.notNil and: { padIndex < padDefs.size }) {
  	  	if (downPads[char].isNil) {
  	  		downPads[char] = padIndex;
  	  		{ pads[padIndex].states = [["", Color.white, padOnColor]]; }.defer;
  	  		padOn.value(padDefs[padIndex][0]);
  	  	};
  	  } {
  	  if (whiteIndex.notNil) {
  	  	var i = whiteIndex;
  	  	var note = keystrokeBaseNote + whiteNoteOrder[i];
  	  	var guiIndex = (octaveOffset * 7) + i;
  	  	if (downKeys[char].isNil and: { guiIndex < whiteKeys.size }) {
  	  		whiteKeys[guiIndex].valueAction = 1;
  	  		dirtEvent.value(note, nil, true);
  
  	  		highlightKey.value(whiteKeys[guiIndex], true);
  	  		downKeys[char] = note;
  	  	};
  	  }
      {
  	  	if (blackIndex.notNil) {
  	  		var i = blackIndex;
  	  		var note = keystrokeBaseNote + blackOffsets[i];
  	  		var guiIndex = (octaveOffset * 7) + i;
  	  		if (downKeys[char].isNil and: { guiIndex < blackKeys.size and: blackKeys[guiIndex].notNil }) {
  	  			blackKeys[guiIndex].valueAction = 1;
  	  			dirtEvent.value(note, nil, true);
  
  	  			highlightKey.value(blackKeys[guiIndex], false);
  	  			downKeys[char] = note;
  	  		};
        };
  	  };
  	  }; // end pad/piano branch
    };
  
    // Key Strokes
  	window.view.keyUpAction = { |view, char, modifiers, unicode, keycode|
  		var octaveOffset = keyStrokeOctave;
  		var note = downKeys[char];
  		var upPadIndex = downPads[char];
  
  		// pad release (q..i): momentary, same as mouse-up on the pad itself
  		if (upPadIndex.notNil) {
  			{ pads[upPadIndex].states = [["", Color.white, padOffColor]]; }.defer;
  			downPads.removeAt(char);
  		};
  
  		if (note.notNil) {
  			killHeldNote.value(note);
  			if (keyToWhiteIndex[char].notNil) {
  				var i = keyToWhiteIndex[char];
  				var guiIndex = (octaveOffset * 7) + i;
  				if (guiIndex < whiteKeys.size) {
  					whiteKeys[guiIndex].valueAction = 0;
  					resetKey.value(whiteKeys[guiIndex], true);
  				};
  			} {
  				if (keyToBlackIndex[char].notNil) {
  					var i = keyToBlackIndex[char];
  					var guiIndex = (octaveOffset * 7) + i;
  					if (guiIndex < blackKeys.size and: blackKeys[guiIndex].notNil) {
  						blackKeys[guiIndex].valueAction = 0;
  						resetKey.value(blackKeys[guiIndex], false);
  					};
  				};
  			};
  			downKeys.removeAt(char);
  		};
  	};
  
  
  	// Draw white keys
  	whiteKeys = Array.fill(numOctaves * 7, { |i|
  		var note = baseNote + ((i div: 7) * 12 + whiteNoteOrder[i % 7]);
  		Button(pianoView, Rect(i * whiteKeyWidth, 0, whiteKeyWidth - 1, whiteKeyHeight))
  		.states_([["", Color.black, Color.white]])
  		.mouseDownAction_({
  			highlightKey.value(whiteKeys[i], true);  // highlight
  			dirtEvent.value(note, nil, true);
  		})
  		.mouseUpAction_({
  			resetKey.value(whiteKeys[i], true);  // reset
  			killHeldNote.value(note);
  		});
  	});
  
  // Draw black keys
  	blackKeys = Array.fill(numOctaves * 7, { |i|
  		var offset = blackOffsets[i % 7];
  		if (offset.notNil) {
  			var note = baseNote + ((i div: 7) * 12 + offset);
  			var x = (i * whiteKeyWidth) + (whiteKeyWidth * 0.75) + 9;
  			Button(pianoView, Rect(x - (blackKeyWidth / 2), 0, blackKeyWidth, blackKeyHeight))
  			.states_([["", Color.white, Color.black]])
  			.mouseDownAction_({
  				highlightKey.value(blackKeys[i], false);  // highlight
  				dirtEvent.value(note, nil, true);
  			})
  			.mouseUpAction_({
  				resetKey.value(blackKeys[i], false);  // reset
  				killHeldNote.value(note);
  			})
  			.canFocus_(false) // don't steal focus from white keys
  		};
  	});
  
  	window.front;
  }
}


