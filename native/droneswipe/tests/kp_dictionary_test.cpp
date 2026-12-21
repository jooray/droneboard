// SPDX-License-Identifier: GPL-3.0-only
// Host test of the .kpd v2 ("DKPD") loader against malformed files.
//
//   kp_dictionary_test <v1 .kpd asset> [random rounds]
//
// The v1 asset is compiled into a valid v2 file the same way the app builds its cache. Then every
// case below damages one field and recomputes the footer hash, as anyone writing such a file
// can, and expects the loader to reject the file. A random round flips bytes in the payload,
// recomputes the hash and, when the loader accepts the result, walks every accessor over every
// id: under AddressSanitizer an out-of-bounds read in an accepted file aborts the test.
#include "kp_dictionary.cpp"  // NOLINT: the test needs FastHash64 and the format constants

#include <cstdlib>
#include <fstream>
#include <functional>
#include <iostream>
#include <iterator>
#include <random>

using namespace droneswipe;

namespace {

using Bytes = std::vector<uint8_t>;

std::string g_tmp;
int g_failures = 0;

Bytes read_file(const std::string& path) {
    std::ifstream in(path, std::ios::binary);
    return Bytes(std::istreambuf_iterator<char>(in), {});
}

void write_file(const std::string& path, const Bytes& b) {
    std::ofstream out(path, std::ios::binary | std::ios::trunc);
    out.write((const char*)b.data(), (std::streamsize)b.size());
}

uint32_t rd32(const Bytes& b, size_t off) { uint32_t v; std::memcpy(&v, b.data() + off, 4); return v; }
void wr32(Bytes& b, size_t off, uint32_t v) { std::memcpy(b.data() + off, &v, 4); }

void refooter(Bytes& b) {
    if (b.size() < kFooterSize) return;
    const size_t payload = b.size() - kFooterSize;
    uint64_t size = b.size();
    std::memcpy(b.data() + payload + 8, &size, 8);
    const uint64_t h = FastHash64::hash(b.data(), payload);
    std::memcpy(b.data() + payload + 16, &h, 8);
}

struct Sec { size_t dir; uint32_t off, len; };

bool find_sec(const Bytes& b, const char tag[4], Sec& out) {
    const uint32_t n = rd32(b, 48);
    for (uint32_t i = 0; i < n; ++i) {
        const size_t e = 56 + (size_t)i * 12;
        if (std::memcmp(b.data() + e, tag, 4) == 0) {
            out = Sec{e, rd32(b, e + 4), rd32(b, e + 8)};
            return true;
        }
    }
    return false;
}

// Offset of u32 element i of a section.
size_t at(const Bytes& b, const char tag[4], size_t i) {
    Sec s{};
    if (!find_sec(b, tag, s)) { std::cerr << "no section " << std::string(tag, 4) << "\n"; std::exit(2); }
    return s.off + i * 4;
}

uint32_t hdr(const Bytes& b, int field) { return rd32(b, 4 + (size_t)field * 4); }  // 2 = n_lower, ...
enum { kNLower = 2, kNVariants = 3, kNKps = 4, kNNodes = 5, kNBig = 6, kNTriCtx = 7, kNTri = 8 };

// Reads every string, variant, key path, n-gram and trie node through the public accessors.
void exercise(KpDictionary& d, uint32_t n_lower, uint32_t n_kps, uint32_t n_nodes) {
    std::vector<int> az;
    for (int c = 'a'; c <= 'z'; ++c) az.push_back(c);
    for (int pass = 0; pass < 2; ++pass) {
        std::vector<int> layout = az;
        if (pass == 1) layout.push_back(0xF1);  // n with tilde: the filtered-children path
        d.set_layout(layout);
        ITrie t = d.itrie();
        size_t sink = 0;
        for (uint32_t n = 0; n < n_nodes; ++n) {
            const uint32_t cc = t.get_child_count(n);
            for (uint32_t i = 0; i < cc && i < 64; ++i) sink += t.get_child(n, i);
            sink += t.is_word(n) + (size_t)t.get_depth(n) + (size_t)t.get_log_frequency(n);
            sink += std::strlen(t.get_word(n));
            if (n) sink += (size_t)t.get_char_idx(n);
        }
        if (sink == 42) std::cerr << "";
    }
    for (uint32_t i = 0; i < n_kps; ++i) {
        const std::string kp(d.kp_word(i));
        for (uint32_t v : d.variants_of(kp)) (void)d.variant(v).surface.size();
    }
    for (uint32_t i = 0; i < n_lower; ++i) {
        const std::string w(d.lower_word(i));
        (void)d.surface_of(i);
        (void)d.lower_id(w);
        (void)d.logp_id(i);
        if (i < 2000) {
            (void)d.pmi((int32_t)i, 0);
            (void)d.pmi3((int32_t)i, (int32_t)(i / 2), i);
            (void)d.predict(-1, (int32_t)i, "", 5);
        }
    }
    for (const char* pre : {"", "a", "s", "th", "\xc3", "zz"}) (void)d.predict(-1, -1, pre, 10);
    (void)d.predict(0, 1, "a", 10);
}

bool loads(const Bytes& b) {
    write_file(g_tmp, b);
    KpDictionary d;
    return d.load_kpd(g_tmp);
}

void expect_rejected(const std::string& name, const Bytes& valid, const std::function<void(Bytes&)>& damage,
                     bool rehash = true) {
    Bytes b = valid;
    damage(b);
    if (rehash) refooter(b);
    if (loads(b)) {
        std::cerr << "FAIL accepted: " << name << "\n";
        ++g_failures;
    } else {
        std::cout << "ok   rejected: " << name << "\n";
    }
}

}  // namespace

int main(int argc, char** argv) {
    if (argc < 2) { std::cerr << "usage: kp_dictionary_test <v1 .kpd> [random rounds]\n"; return 2; }
    const int rounds = argc > 2 ? std::atoi(argv[2]) : 300;
    const char* tmpdir = std::getenv("TMPDIR");
    g_tmp = std::string(tmpdir ? tmpdir : "/tmp") + "/kp_dictionary_test.kpd2";

    Bytes valid;
    {
        KpDictionary v1;
        if (!v1.load_kpd(argv[1]) || v1.format_version() != 1) { std::cerr << "cannot load v1 " << argv[1] << "\n"; return 2; }
        if (!v1.save_v2(g_tmp)) { std::cerr << "save_v2 failed\n"; return 2; }
        valid = read_file(g_tmp);
    }
    const uint32_t n_lower = hdr(valid, kNLower), n_kps = hdr(valid, kNKps), n_nodes = hdr(valid, kNNodes);
    const uint32_t n_variants = hdr(valid, kNVariants);
    {
        KpDictionary d;
        write_file(g_tmp, valid);
        if (!d.load_kpd(g_tmp) || d.format_version() != 2) { std::cerr << "FAIL: the valid v2 file is rejected\n"; return 1; }
        exercise(d, n_lower, n_kps, n_nodes);
        std::cout << "ok   valid file loads: " << n_lower << " words, " << n_kps << " key paths, " << n_nodes << " nodes\n";
    }
    const uint32_t big = 0x7FFFFFF0u;

    // header and framing
    expect_rejected("wrong magic", valid, [](Bytes& b) { std::memcpy(b.data(), "DKPX", 4); });
    expect_rejected("version 3", valid, [](Bytes& b) { wr32(b, 4, 3); });
    expect_rejected("footer hash not recomputed", valid, [](Bytes& b) { b[100] ^= 0x55; }, false);
    expect_rejected("truncated to half", valid, [](Bytes& b) { b.resize(b.size() / 2); });
    expect_rejected("truncated to the header", valid, [](Bytes& b) { b.resize(60); });
    expect_rejected("oversized n_lower", valid, [&](Bytes& b) { wr32(b, 4 + kNLower * 4, big); });
    expect_rejected("oversized n_kps", valid, [&](Bytes& b) { wr32(b, 4 + kNKps * 4, big); });
    expect_rejected("n_sections 1000", valid, [](Bytes& b) { wr32(b, 48, 1000); });
    expect_rejected("section past the end", valid, [&](Bytes& b) { Sec s{}; find_sec(b, "LWPL", s); wr32(b, s.dir + 4, (uint32_t)b.size()); });
    expect_rejected("section shortened (truncated LWOF)", valid, [&](Bytes& b) { Sec s{}; find_sec(b, "LWOF", s); wr32(b, s.dir + 8, s.len / 2); });
    expect_rejected("misaligned section", valid, [&](Bytes& b) { Sec s{}; find_sec(b, "VARS", s); wr32(b, s.dir + 4, s.off + 1); });

    // trie
    expect_rejected("TCHS not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "TCHS", 1), rd32(b, at(b, "TCHS", 3)) + 5); });
    expect_rejected("TCHS child past n_nodes", valid, [&](Bytes& b) { wr32(b, at(b, "TCHS", n_nodes - 1), n_nodes + 1000); });
    // the decoder trusts the shape of the trie: children are deeper and have larger ids, and
    // without the "non a-z" flag every node below the root is a letter a-z
    auto sec_off = [&](const Bytes& b, const char* tag) { Sec s{}; find_sec(b, tag, s); return (size_t)s.off; };
    expect_rejected("child one level too deep", valid, [&](Bytes& b) {
        const size_t c = rd32(b, at(b, "TCHS", 0));  // first child of the root (BFS)
        const size_t o = sec_off(b, "TNDP") + c * 2;
        b[o] = (uint8_t)(b[o] + 1);
    });
    expect_rejected("node char outside a-z without the flag", valid, [&](Bytes& b) {
        wr32(b, 8, rd32(b, 8) & ~2u);  // clear kFlagTrieHasNonAz
        b[sec_off(b, "TNCH") + 1] = '\'';
    });
    expect_rejected("TNTM key path id >= n_kps", valid, [&](Bytes& b) {
        for (uint32_t n = 0; n < n_nodes; ++n) if ((int32_t)rd32(b, at(b, "TNTM", n)) >= 0) { wr32(b, at(b, "TNTM", n), n_kps); break; }
    });
    expect_rejected("TNTM negative id", valid, [&](Bytes& b) { wr32(b, at(b, "TNTM", 1), (uint32_t)-7); });

    // strings
    expect_rejected("LWOF offset past the pool", valid, [&](Bytes& b) { wr32(b, at(b, "LWOF", n_lower / 2), 0xFFFFFF00u); });
    expect_rejected("LWOF not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "LWOF", 3), rd32(b, at(b, "LWOF", 1))); });
    expect_rejected("LWOF string without its NUL", valid, [&](Bytes& b) { wr32(b, at(b, "LWOF", 2), rd32(b, at(b, "LWOF", 2)) + 1); });
    expect_rejected("KPOF offset past the pool", valid, [&](Bytes& b) { wr32(b, at(b, "KPOF", n_kps / 2), 0xFFFFFF00u); });
    expect_rejected("KPOF string without its NUL", valid, [&](Bytes& b) { wr32(b, at(b, "KPOF", 2), rd32(b, at(b, "KPOF", 2)) + 1); });

    // variants
    expect_rejected("BEST variant id >= n_variants", valid, [&](Bytes& b) { wr32(b, at(b, "BEST", 0), n_variants); });
    expect_rejected("KPVS not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "KPVS", 1), rd32(b, at(b, "KPVS", 2)) + 3); });
    expect_rejected("KPVI variant id >= n_variants", valid, [&](Bytes& b) { wr32(b, at(b, "KPVI", 0), n_variants + 1); });
    expect_rejected("VARS lower id >= n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "VARS", 0), n_lower); });
    expect_rejected("VARS surface past VRPL", valid, [&](Bytes& b) {
        Sec s{}; find_sec(b, "VARS", s);
        wr32(b, s.off + 4, 0x7FFFFF00u);   // variant 0: surf_off
        b[s.off + 8] = 0xFF; b[s.off + 9] = 0x00;  // surf_len 255
    });

    // n-grams
    expect_rejected("BGST not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "BGST", 1), 0xFFFFu + rd32(b, at(b, "BGST", 2))); });
    if (hdr(valid, kNBig) > 0)
        expect_rejected("BGWD word id >= n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "BGWD", 0), n_lower + 9); });
    if (hdr(valid, kNTriCtx) > 0) {
        expect_rejected("TGST not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "TGST", 1), rd32(b, at(b, "TGST", 2)) + 1000); });
        if (hdr(valid, kNTri) > 0)
            expect_rejected("TGWD word id >= n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "TGWD", 0), n_lower); });
    }

    // predict tables
    expect_rejected("TOPW word id >= n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "TOPW", 0), n_lower); });
    expect_rejected("TPBS not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "TPBS", 'a'), rd32(b, at(b, "TPBS", 'b')) + 1); });
    expect_rejected("TPBI word id >= n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "TPBI", 0), n_lower + 1); });
    expect_rejected("BYRG past n_lower", valid, [&](Bytes& b) { wr32(b, at(b, "BYRG", 256), n_lower + 1); });
    expect_rejected("BYRG not monotonic", valid, [&](Bytes& b) { wr32(b, at(b, "BYRG", 'b'), rd32(b, at(b, "BYRG", 'a')) - 1); });

    // random damage: what the loader accepts must be safe to use
    std::mt19937_64 rng(12345);
    const size_t payload = valid.size() - kFooterSize;
    int accepted = 0;
    for (int r = 0; r < rounds; ++r) {
        Bytes b = valid;
        const int flips = 1 + (int)(rng() % 4);
        for (int f = 0; f < flips; ++f) {
            const size_t pos = rng() % payload;
            switch (rng() % 3) {
                case 0: b[pos] ^= (uint8_t)(1u << (rng() % 8)); break;
                case 1: b[pos] = (uint8_t)rng(); break;
                default: if (pos + 4 <= payload) wr32(b, pos, (uint32_t)rng()); break;
            }
        }
        refooter(b);
        write_file(g_tmp, b);
        KpDictionary d;
        if (d.load_kpd(g_tmp)) {
            ++accepted;
            exercise(d, hdr(b, kNLower), hdr(b, kNKps), hdr(b, kNNodes));
        }
    }
    std::cout << "ok   random damage: " << rounds << " rounds, " << accepted << " accepted files read without a fault\n";
    std::remove(g_tmp.c_str());
    if (g_failures) { std::cerr << g_failures << " malformed files were accepted\n"; return 1; }
    std::cout << "all passed\n";
    return 0;
}
