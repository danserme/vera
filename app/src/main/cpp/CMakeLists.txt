cmake_minimum_required(VERSION 3.22.1)

project("vera")

# --- GLOBAL PERFORMANCE FLAGS ---
# Use standard O3 optimization and disable debug asserts
set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O3 -DNDEBUG -fPIC -fomit-frame-pointer -fno-stack-protector")
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3 -DNDEBUG -fPIC -fomit-frame-pointer -fno-stack-protector")

# Standard ARM64 NEON (compatible with all arm64-v8a devices)
if(ANDROID_ABI STREQUAL "arm64-v8a")
    add_definitions(-DGGML_USE_NEON=1 -DGGML_NEON=1 -D__ARM_NEON=1 -D__aarch64__=1)
endif()

# Whisper.cpp configuration
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GGML_NEON ON CACHE BOOL "" FORCE)
set(GGML_ARM_FMA ON CACHE BOOL "" FORCE)

# Fetch whisper.cpp
include(FetchContent)
FetchContent_Declare(
    whisper
    GIT_REPOSITORY https://github.com/ggerganov/whisper.cpp.git
    GIT_TAG v1.7.1
)
FetchContent_MakeAvailable(whisper)

# Force optimization on all fetched targets
foreach(target ggml ggml-cpu whisper)
    if(TARGET ${target})
        target_compile_options(${target} PRIVATE -O3)
        target_compile_definitions(${target} PUBLIC
            GGML_USE_NEON=1
            GGML_NEON=1
            __ARM_NEON=1
            GGML_ARM_FMA=1
            NDEBUG
        )
    endif()
endforeach()

add_library(whisper-native SHARED native-lib.cpp)

target_include_directories(whisper-native PRIVATE
    ${whisper_SOURCE_DIR}
    ${whisper_SOURCE_DIR}/include
)

target_link_libraries(whisper-native whisper log)
