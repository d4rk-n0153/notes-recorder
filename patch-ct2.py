#!/usr/bin/env python3
# armv7 NEON support for CTranslate2 (upstream only defines NEON for arm64
# and uses AArch64-only intrinsics in vec_neon.h)
import pathlib, sys
root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "ct2-src")
p = root / "src/cpu/cpu_isa.h"; t = p.read_text()
t = t.replace("#elif defined(CT2_ARM64_BUILD)\n      NEON,",
              "#elif defined(CT2_ARM64_BUILD) || defined(__ARM_NEON)\n      NEON,")
p.write_text(t)
p = root / "src/cpu/vec_neon.h"; t = p.read_text()
repls = [
 ("""      static inline value_type div(value_type a, value_type b) {
        return vdivq_f32(a, b);
      }""",
  """      static inline value_type div(value_type a, value_type b) {
#if defined(__aarch64__)
        return vdivq_f32(a, b);
#else
        float temp[4] = {a[0]/b[0], a[1]/b[1], a[2]/b[2], a[3]/b[3]};
        return load(temp);
#endif
      }"""),
 ("""      static inline value_type mul_add(value_type a, value_type b, value_type c) {
        return vfmaq_f32(c, a, b);
      }""",
  """      static inline value_type mul_add(value_type a, value_type b, value_type c) {
#if defined(__aarch64__)
        return vfmaq_f32(c, a, b);
#else
        return vmlaq_f32(c, a, b);
#endif
      }"""),
 ("""      static inline float reduce_add(value_type a) {
        return vaddvq_f32(a);
      }""",
  """      static inline float reduce_add(value_type a) {
#if defined(__aarch64__)
        return vaddvq_f32(a);
#else
        return a[0]+a[1]+a[2]+a[3];
#endif
      }"""),
 ("""      static inline float reduce_max(value_type a) {
        return vmaxvq_f32(a);
      }""",
  """      static inline float reduce_max(value_type a) {
#if defined(__aarch64__)
        return vmaxvq_f32(a);
#else
        float m=a[0]; if(a[1]>m)m=a[1]; if(a[2]>m)m=a[2]; if(a[3]>m)m=a[3]; return m;
#endif
      }"""),
]
for old, new in repls:
    if old in t: t = t.replace(old, new)
p.write_text(t)
print("patched")
