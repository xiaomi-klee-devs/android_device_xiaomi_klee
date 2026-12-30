#include <stdint.h>

extern "C" uint64_t _ZNK11unwindstack3Elf8GetRelPcEmPNS_7MapInfoE(
        const void* self, uint64_t pc, void* map_info);

extern "C" uint64_t _ZN11unwindstack3Elf8GetRelPcEmPNS_7MapInfoE(
        void* self, uint64_t pc, void* map_info) {
    return _ZNK11unwindstack3Elf8GetRelPcEmPNS_7MapInfoE(self, pc, map_info);
}
