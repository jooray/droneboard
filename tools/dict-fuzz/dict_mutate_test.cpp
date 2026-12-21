// SPDX-License-Identifier: GPL-3.0-only
// Deterministic test of the native .dict reader against damaged files.
//
//   dict_mutate_test <seed.dict>... [--rounds N]
//
// Each seed must load. Then fixed cases damage the header, and N rounds per seed damage random
// bytes (and grow multi-character strings, which is how a word gets longer than the reader's
// buffer). Every damaged file is opened and, if accepted, read in full. Under AddressSanitizer a
// read or write outside the file or a buffer aborts the test; otherwise it passes.
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iostream>
#include <iterator>
#include <random>
#include <string>
#include <vector>

#include "read_dict.h"

namespace {

using Bytes = std::vector<uint8_t>;

std::string g_path;

bool load(const Bytes &b) {
    std::ofstream(g_path, std::ios::binary | std::ios::trunc).write((const char *)b.data(), (std::streamsize)b.size());
    return dict_fuzz::readWholeDictionary(g_path, static_cast<int>(b.size()));
}

void put32be(Bytes &b, size_t pos, uint32_t v) {
    for (int i = 0; i < 4; ++i) b[pos + i] = (uint8_t)(v >> (24 - 8 * i));
}

}  // namespace

int main(int argc, char **argv) {
    std::vector<std::string> seeds;
    int rounds = 2000;
    for (int i = 1; i < argc; ++i) {
        if (std::string(argv[i]) == "--rounds" && i + 1 < argc) rounds = std::atoi(argv[++i]);
        else seeds.push_back(argv[i]);
    }
    if (seeds.empty()) { std::cerr << "usage: dict_mutate_test <seed.dict>... [--rounds N]\n"; return 2; }
    g_path = std::string(getenv("TMPDIR") ? getenv("TMPDIR") : "/tmp") + "/dict_mutate_test.dict";

    int failures = 0;
    {
        // codePointTable given twice, a short table first: the reader keeps the first one, so a
        // one-byte character that only the second table covers would index past the first
        const std::string key = "codePointTable";
        Bytes b = {0x9B, 0xC1, 0x3A, 0xFE, 0x00, 0xCA, 0x00, 0x00, 0, 0, 0, 0};
        auto attr = [&](size_t n) {
            b.insert(b.end(), key.begin(), key.end()); b.push_back(0x1F);
            b.insert(b.end(), n, 'a'); b.push_back(0x1F);
        };
        attr(1);
        attr(224);
        put32be(b, 8, (uint32_t)b.size());
        for (uint8_t x : {0x01, 0x10, 0xFF, 0x80}) b.push_back(x);  // one terminal node, char index 223
        if (load(b)) { std::cerr << "FAIL: accepted a repeated codePointTable\n"; ++failures; }
        else std::cout << "ok   repeated codePointTable rejected\n";
    }
    for (const auto &seed : seeds) {
        std::ifstream in(seed, std::ios::binary);
        const Bytes valid((std::istreambuf_iterator<char>(in)), {});
        if (valid.size() < 16 || !load(valid)) { std::cerr << "FAIL: seed does not load: " << seed << "\n"; ++failures; continue; }
        uint32_t headerSize = 0;
        for (int i = 0; i < 4; ++i) headerSize = (headerSize << 8) | valid[8 + i];

        struct Case { const char *name; void (*damage)(Bytes &, uint32_t); };
        const Case cases[] = {
            {"header size past the end", [](Bytes &b, uint32_t) { put32be(b, 8, 0x7FFFFFF0u); }},
            {"header size = file size", [](Bytes &b, uint32_t) { put32be(b, 8, (uint32_t)b.size()); }},
            {"header size too small", [](Bytes &b, uint32_t) { put32be(b, 8, 4); }},
            {"header attribute without terminator", [](Bytes &b, uint32_t h) {
                for (uint32_t i = 12; i < h; ++i) if (b[i] == 0x1F) b[i] = 'x'; }},
            {"truncated body", [](Bytes &b, uint32_t h) { b.resize(h + 3); }},
            {"truncated to header", [](Bytes &b, uint32_t h) { b.resize(h); }},
        };
        for (const auto &c : cases) {
            Bytes b = valid;
            c.damage(b, headerSize);
            load(b);  // must not fault; acceptance is not required to be false for every case
            std::cout << "ok   " << c.name << " (" << seed << ")\n";
        }

        std::mt19937_64 rng(4242);
        int accepted = 0;
        for (int r = 0; r < rounds; ++r) {
            Bytes b = valid;
            const int flips = 1 + (int)(rng() % 6);
            for (int f = 0; f < flips; ++f) {
                const size_t pos = rng() % b.size();
                switch (rng() % 4) {
                    case 0: b[pos] ^= (uint8_t)(1u << (rng() % 8)); break;
                    case 1: b[pos] = (uint8_t)rng(); break;
                    case 2: {  // drop a string terminator: strings and words run on
                        for (size_t i = pos; i < b.size(); ++i) if (b[i] == 0x1F) { b[i] = 'a' + rng() % 26; break; }
                        break;
                    }
                    default: if (pos > 12) b[pos] |= 0x20; break;  // "has multiple chars" in a flags byte
                }
            }
            if (load(b)) ++accepted;
        }
        std::cout << "ok   " << rounds << " damaged copies of " << seed << ", " << accepted << " accepted and read without a fault\n";
    }
    std::remove(g_path.c_str());
    if (failures) return 1;
    std::cout << "all passed\n";
    return 0;
}
