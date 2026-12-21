# SPDX-License-Identifier: GPL-3.0-only
# Host tests of the native reader of imported .dict files (AOSP format, app/src/main/jni), built with
# AddressSanitizer and UBSan. They need only a C++17 compiler and a JDK's include directory (jni.h).
#   cmake -S tools/dict-fuzz -B build/dict-fuzz -DCMAKE_CXX_COMPILER=/opt/homebrew/opt/llvm/bin/clang++
#   cmake --build build/dict-fuzz -j
#   build/dict-fuzz/dict_mutate_test app/src/main/assets/dicts/emoji_en.dict app/src/main/assets/dicts/main_sk.dict
#   build/dict-fuzz/dict_fuzz -max_len=600000 -max_total_time=600 <corpus dir with seed .dict files>
# dict_fuzz (libFuzzer) is built only when the compiler supports -fsanitize=fuzzer (Homebrew LLVM does,
# Apple clang does not).
cmake_minimum_required(VERSION 3.17)
project(dict_fuzz LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
if(NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE RelWithDebInfo)
endif()
find_package(JNI REQUIRED COMPONENTS JVM)

set(JNI_SRC ${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/jni/src)
file(GLOB_RECURSE CORE_SOURCES ${JNI_SRC}/*.cpp)
set(SAN -fsanitize=address,undefined -fno-omit-frame-pointer)

include(CheckCXXSourceCompiles)
set(CMAKE_REQUIRED_FLAGS -fsanitize=fuzzer)
check_cxx_source_compiles("extern \"C\" int LLVMFuzzerTestOneInput(const unsigned char*, unsigned long) { return 0; }" HAVE_LIBFUZZER)
unset(CMAKE_REQUIRED_FLAGS)

# an object library: Homebrew LLVM's archives do not link with Apple's ld
add_library(latinime_core OBJECT ${CORE_SOURCES})
target_include_directories(latinime_core PUBLIC ${JNI_SRC} ${JNI_INCLUDE_DIRS})
target_compile_options(latinime_core PRIVATE -w ${SAN})
if(HAVE_LIBFUZZER)
    target_compile_options(latinime_core PRIVATE -fsanitize=fuzzer-no-link)
endif()

add_executable(dict_mutate_test dict_mutate_test.cpp)
target_link_libraries(dict_mutate_test PRIVATE latinime_core)
target_compile_options(dict_mutate_test PRIVATE ${SAN})
target_link_options(dict_mutate_test PRIVATE ${SAN})

if(HAVE_LIBFUZZER)
    add_executable(dict_fuzz dict_fuzz.cpp)
    target_link_libraries(dict_fuzz PRIVATE latinime_core)
    target_compile_options(dict_fuzz PRIVATE ${SAN} -fsanitize=fuzzer)
    target_link_options(dict_fuzz PRIVATE ${SAN} -fsanitize=fuzzer)
endif()
