// SPDX-License-Identifier: GPL-3.0-only
// libFuzzer target: every input is written to a file and read as an imported dictionary.
#include <unistd.h>

#include <cstdio>
#include <cstdlib>
#include <string>

#include "read_dict.h"

extern "C" int LLVMFuzzerTestOneInput(const uint8_t *data, size_t size) {
    static const std::string path = std::string(getenv("TMPDIR") ? getenv("TMPDIR") : "/tmp")
            + "/dict_fuzz-" + std::to_string(getpid()) + ".dict";
    FILE *f = fopen(path.c_str(), "wb");
    if (!f) return 0;
    fwrite(data, 1, size, f);
    fclose(f);
    dict_fuzz::readWholeDictionary(path, static_cast<int>(size));
    return 0;
}
