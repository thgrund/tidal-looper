TidalLooper {

	var dirt;

	var <>lname = "loop", <>linput = 0;
	var <>channels = 1;
	var <>pLevel = 1.0, <>rLevel = 1.0; //replace behaviour
	var <>numBuffers = 8;
	var <>looperSynth;
	var <>persistPath = "~/Music/Loops/";
	var <>latencyFineTuning = 0.04;
	var >looperStartEvent, >looperEndEvent;
	var >recordSource = "in";
	var >debugMode = false;

	var currentCycleValues, currentRecordSynth, currentInput, currentChannels;
	var loopCalls = 0;

	classvar internalPLevel = 0.0;

	*new { |dirt|
		^super.newCopyArgs(dirt).init
	}

	init {
		if ( (dirt.isNil == true), {
			"No dirt instance was passed. Abort tidal looper initialization.".postln;
		}, {
			"".postln;
			"---- initialize TidalLooper ----".postln;

			this.loadSynthDefs;

			this.prCreateLooperFunctions.keysValuesDo{ |key, func|
				("function " ++ key ++ " was successfully loaded.").postln;
				dirt.soundLibrary.addSynth( key, (play: func));
			};

			currentCycleValues = [];
		});
   }

	loadSynthDefs { |path|
		var filePaths;
		path = path ?? { "../synths".resolveRelative };
		filePaths = pathMatch(standardizePath(path +/+ "*"));
		filePaths.do { |filepath|
			if(filepath.splitext.last == "scd") {
				(dirt:this).use { filepath.load }; "loading synthdefs in %\n".postf(filepath)
			}
		}
	}

	prMapTidalParameter {
		if (~linput.isNil) {~linput = linput};
		if (~lname.isNil) {~lname = lname};
		if (~n == \none, {~n = 0.0});
		if (~loopCalls.isNil) {~loopCalls = loopCalls};
	}

	prCreateLooperFunctions {
		var synths = ();

		synths[\looper] = {
			arg event;

			var newBuffer;
			var modN;
			var currentValueDict = Dictionary.newFrom(currentCycleValues);
			var inputChannels;
			var env = currentEnvironment;

			var localRecordSource;

			if (env.at(\recordSource).notNil, {
				localRecordSource = env.at(\recordSource);
			}, {
				localRecordSource = recordSource;
			});

			if (~linput.isNil, {
				currentInput = linput;
			}, {
				currentInput = ~linput;
			});

			if (~channels.isNil, {
				currentChannels = channels;
			}, {
				currentChannels = ~channels;
			});

			inputChannels = Array.series(currentChannels,currentInput,1);

			loopCalls = loopCalls + 1;

			this.prMapTidalParameter;

			modN = ~n % numBuffers;

			newBuffer = Buffer.alloc(dirt.server, dirt.server.sampleRate * (~delta.value),currentChannels);

			if (dirt.soundLibrary.buffers[~lname.asSymbol].size != numBuffers, {
				numBuffers.do({
					// Add empty buffer to access the list element later
					dirt.soundLibrary.addBuffer(
						~lname.asSymbol,
						Buffer.alloc(dirt.server, 0, currentChannels),
						true
					);
				});
			});

			if (((~s == \rlooper) || (~s == \looper)) ||
				(~s == \olooper) ||
				((~s == \slooper) && (~dirt.soundLibrary.buffers[~lname.asSymbol][modN].numFrames == 0)), {

					// Allocate new buffer with a size based on the delta value
					dirt.server.makeBundle(~latency + 0.01, {
						var createBuffers = {
							var bufferEvent;
							bufferEvent = dirt.soundLibrary.makeEventForBuffer(newBuffer);
							bufferEvent[\notYetRead] = false;
							dirt.soundLibrary.buffers[~lname.asSymbol].put(modN, newBuffer);
							dirt.soundLibrary.bufferEvents[~lname.asSymbol].put(modN, bufferEvent);
						};

						if ( ((~s == \rlooper) || (~s == \looper)), {
							// Replace mode
							if (dirt.soundLibrary.buffers[~lname.asSymbol].at(modN).notNil {
								dirt.soundLibrary.buffers[~lname.asSymbol].at(modN).free
							});

							createBuffers.value();
						});

						if (~s == \olooper ,{
							// Overdub mode
							if (dirt.soundLibrary.buffers[~lname.asSymbol].at(modN).duration == 0.0, {
								dirt.soundLibrary.buffers[~lname.asSymbol].at(modN).free;
								createBuffers.value();
							});
						});

						if (~s == \slooper, {
							createBuffers.value();
						});
					});

					Routine {
						var synthName;

						if (looperSynth.isNil, {
							if (localRecordSource.asSymbol == \out, {
								synthName = "buffRecordOut" ++ currentChannels;
								inputChannels = dirt.orbits[currentInput].dryBus.index;
							}, {
    						synthName = "buffRecord" ++ currentChannels;
							});
						}, synthName = looperSynth);

						looperStartEvent.value(env);

						(~latency+latencyFineTuning).wait;

						if (debugMode, {
							format("Recording Started. [Looper type: % , buffer name: %,  position: %]\n", ~s, ~lname, ~n).post;
						});

						Synth((synthName).asSymbol,
							[input: inputChannels, pLevel: internalPLevel, rLevel: this.rLevel, buffer: dirt.soundLibrary.buffers[~lname.asSymbol][modN]],
							dirt.server
						);
    			}.play;
					Routine {
						(~delta.value + 0.1).wait;
						looperEndEvent.value(env);

						if (debugMode, {
							format("Recording Stopped. [Looper type: % , buffer name: %,  position: %]\n", ~s, ~lname, ~n).post;
						});

					}.play;
				}, {
					if (debugMode, {
						format("Looper % was executed but nothing was recorded. [buffer: name %,  position: %]\n", ~s, ~lname, ~n).post;
					}, {"".post;});

			});
		};


		synths[\olooper] = {
			internalPLevel = pLevel;
			synths[\looper].value();
		};

		synths[\rlooper] = {
			internalPLevel = 0.0;
			synths[\looper].value();
		};

		synths[\slooper] = {
			internalPLevel = 0.0;
			synths[\looper].value();
		};

		synths[\freeLoops] = {

			this.prMapTidalParameter;

			if (~n.isNil, {
				dirt.soundLibrary.freeSoundFiles(~lname.asSymbol);
			});

			if (dirt.soundLibrary.buffers[~lname.asSymbol].notNil && ~n.notNil, {
				var	modN = ~n % numBuffers;

				dirt.soundLibrary.buffers[~lname.asSymbol].at(modN).free;
				dirt.soundLibrary.buffers[~lname.asSymbol].put(modN, Buffer.alloc(dirt.server, 0, currentChannels));
			});

		};

		synths[\persistLoops] = {
			this.prMapTidalParameter;

			[~lname].postln;

			this.persistLoops.value(~lname);
		};

		^synths;
	}

	freeLoops { | lname = "loop" |
		this.prMapTidalParameter;
		dirt.soundLibrary.freeSoundFiles(lname.asSymbol);
	}

	persistLoops { | lname = "loop" |
		var abspath;

		this.prMapTidalParameter;

		abspath = this.persistPath.standardizePath ++ lname.asSymbol;

		File.mkdir(abspath);

		numBuffers.do({ |index|
			if (dirt.soundLibrary.buffers[lname.asSymbol][index].numFrames > 0, {
				dirt.soundLibrary.buffers[lname.asSymbol][index].write(
					abspath ++ "/" + index ++ ".aiff"
				);
			});
		})
	}

	gui { |padDefs|

		var pianoKeyboadView = PianoKeyboard.new;

		// optional override of the default pad grid (list of [name, CC] pairs);
		// nil keeps the built-in PianoKeyboard defaults
		if (padDefs.notNil, {
			pianoKeyboadView.padDefs = padDefs;
		});

		pianoKeyboadView.createUI(dirt, this);
	}

}
