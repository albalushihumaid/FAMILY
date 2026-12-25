// H.J.S NES audio worklet processor.
// Runs on the dedicated audio rendering thread (not the main thread),
// which avoids the crackle/pop artifacts of ScriptProcessorNode.
// Samples arrive as {type:"audio", left:Float32Array, right:Float32Array}
// posted from the main thread; mute is handled here with a short smooth ramp.
class HJSNESProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this.capacity = 32768;
    this.bufferL = new Float32Array(this.capacity);
    this.bufferR = new Float32Array(this.capacity);
    this.readPos = 0;
    this.writePos = 0;
    this.gain = 0.7;
    this.targetGain = 0.7;
    this.port.onmessage = (e) => {
      const d = e.data;
      if (!d) return;
      if (d.type === "audio") {
        const left = d.left, right = d.right;
        for (let i = 0; i < left.length; i++) {
          this.bufferL[this.writePos] = left[i];
          this.bufferR[this.writePos] = right[i];
          this.writePos = (this.writePos + 1) % this.capacity;
          // Drop oldest samples instead of the newest when we fall behind.
          if (this.writePos === this.readPos) {
            this.readPos = (this.readPos + 256) % this.capacity;
          }
        }
      } else if (d.type === "gain") {
        this.targetGain = d.value;
      } else if (d.type === "clear") {
        this.readPos = 0;
        this.writePos = 0;
      }
    };
  }
  process(inputs, outputs) {
    const outL = outputs[0][0];
    const outR = outputs[0][1] || outputs[0][0];
    const frames = outL.length;
    const avail = (this.writePos - this.readPos + this.capacity) % this.capacity;
    const step = (this.targetGain - this.gain) / Math.max(1, frames);
    for (let i = 0; i < frames; i++) {
      this.gain += step;
      if (i < avail) {
        outL[i] = this.bufferL[this.readPos] * this.gain;
        outR[i] = this.bufferR[this.readPos] * this.gain;
        this.readPos = (this.readPos + 1) % this.capacity;
      } else {
        outL[i] = 0;
        outR[i] = 0;
      }
    }
    if (Math.abs(this.targetGain - this.gain) < 0.001) this.gain = this.targetGain;
    return true;
  }
}
registerProcessor("hjs-nes-processor", HJSNESProcessor);
