// SPDX-License-Identifier: GPL-3.0-only
// Opens a .dict the way BinaryDictionary does and reads everything a keyboard reads from it.
#pragma once

#include <cstdint>
#include <cstdio>
#include <string>

#include "dictionary/interface/ngram_listener.h"
#include "dictionary/property/word_property.h"
#include "dictionary/structure/dictionary_structure_with_buffer_policy_factory.h"
#include "dictionary/utils/binary_dictionary_shortcut_iterator.h"
#include "utils/int_array_view.h"

namespace dict_fuzz {

struct CountingListener : latinime::NgramListener {
    long sum = 0;
    void onVisitEntry(const int, const int targetWordId) override { sum += targetWordId; }
};

// Returns whether the file was accepted. Faults are what AddressSanitizer reports.
inline bool readWholeDictionary(const std::string &path, const int size) {
    using namespace latinime;
    auto policy = DictionaryStructureWithBufferPolicyFactory::newPolicyForExistingDictFile(
            path.c_str(), 0, size, false /* isUpdatable */);
    if (!policy) return false;
    char property[256];
    policy->getProperty("DICTIONARY", 10, property, sizeof(property));
    int token = 0;
    int words = 0;
    int codePoints[MAX_WORD_LENGTH];
    do {
        int length = 0;
        token = policy->getNextWordAndNextToken(token, codePoints, &length);
        if (length <= 0 || length > MAX_WORD_LENGTH) continue;
        const int wordId = policy->getWordId(CodePointArrayView(codePoints, length), false);
        if (wordId == NOT_A_WORD_ID) continue;
        policy->getProbabilityOfWord(WordIdArrayView(), wordId);
        int out[MAX_WORD_LENGTH];
        policy->getCodePointsAndReturnCodePointCount(wordId, MAX_WORD_LENGTH, out);
        (void)policy->getWordProperty(CodePointArrayView(codePoints, length));
        CountingListener listener;
        const int prev[1] = {wordId};
        policy->iterateNgramEntries(WordIdArrayView(prev, 1), &listener);
        auto shortcuts = policy->getShortcutIterator(wordId);
        int target[MAX_WORD_LENGTH];
        int targetLength = 0;
        bool whitelist = false;
        for (int i = 0; i < 64 && shortcuts.hasNextShortcutTarget(); ++i) {
            shortcuts.nextShortcutTarget(MAX_WORD_LENGTH, target, &targetLength, &whitelist);
        }
    } while (token != 0 && ++words < 5000 && !policy->isCorrupted());
    return true;
}

}  // namespace dict_fuzz
