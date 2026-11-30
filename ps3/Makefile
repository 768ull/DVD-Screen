# DVD Screen - native PS3/PPU homebrew
# Requires ps3dev + PSL1GHT and the SDL2 PPU port from ps3libraries stage 14.

.SUFFIXES:

LOCAL_ONLY_GOALS := test audit assets prepare-package clean
ifeq ($(strip $(PSL1GHT)),)
ifneq ($(strip $(filter-out $(LOCAL_ONLY_GOALS),$(MAKECMDGOALS))),)
$(error "Set PSL1GHT to the PSL1GHT SDK directory")
endif
ifneq ($(strip $(MAKECMDGOALS)),)
ifeq ($(strip $(filter-out $(LOCAL_ONLY_GOALS),$(MAKECMDGOALS))),)
HOST_ONLY_BUILD := 1
endif
else
$(error "Set PSL1GHT to the PSL1GHT SDK directory")
endif
else
ifeq ($(strip $(PS3DEV)),)
$(error "Set PS3DEV to the PS3 toolchain directory")
endif
endif

ifneq ($(strip $(PSL1GHT)),)
ifeq ($(origin LD),default)
LD := ppu-gcc
endif
ifeq ($(origin CXX),default)
CXX := ppu-g++
endif
endif

TARGET := dvd_screen_ps3
TITLE := DVD Screen
APPID := DVDS00001
CONTENTID := UP0001-$(APPID)_00-0000000000000000
BUILD := build
BUILDDIR := $(CURDIR)/$(BUILD)
SOURCES := src
OFILES := $(patsubst $(SOURCES)/%.cpp,$(BUILD)/%.o,$(wildcard $(SOURCES)/*.cpp))
INCLUDES := src
ICON0 := assets/xmb/ICON0.PNG
PKGFILES := package/pkgfiles
SFOXML ?= $(PS3DEV)/bin/sfo.xml
SDL2_CONFIG ?= $(PS3DEV)/portlibs/ppu/bin/sdl2-config
HOST_CXX ?= g++

CXXFLAGS += -std=gnu++11 -O2 -mcpu=cell -Wall -Wextra -fno-exceptions -fno-rtti
INCLUDES += $(PS3DEV)/portlibs/ppu/include/SDL2
LIBPATHS += -L$(PS3DEV)/portlibs/ppu/lib
LIBS += -lSDL2 -lm -lstdc++

ifneq ($(wildcard $(SDL2_CONFIG)),)
CXXFLAGS += $(shell $(SDL2_CONFIG) --cflags)
SDL2_CONFIG_LIBS := $(shell $(SDL2_CONFIG) --libs | sed 's/-Wl,--no-undefined//g')
LIBS += $(SDL2_CONFIG_LIBS)
endif

ifneq ($(strip $(PSL1GHT)),)
include $(PSL1GHT)/ppu_rules
CXXFLAGS += $(LIBPSL1GHT_INC)
LIBPATHS += $(LIBPSL1GHT_LIB)
LIBS += -lgcm_sys -lrsx -lsysutil -lio -laudio -lrt -llv2
endif

.PHONY: pkg test audit assets prepare-package clean

$(BUILD)/%.o: $(SOURCES)/%.cpp
	mkdir -p $(BUILD)
	$(CXX) $(DEPSOPT) $(CXXFLAGS) $(addprefix -I,$(INCLUDES)) -c $< -o $@ $(ERROR_FILTER)

assets:
	python3 tools/generate_assets.py

prepare-package: assets
	mkdir -p package/pkgfiles/USRDIR/assets
	cp assets/xmb/PIC1.PNG package/pkgfiles/PIC1.PNG
	cp assets/app/dvd_video.bmp package/pkgfiles/USRDIR/assets/dvd_video.bmp
	cp assets/app/dvd_classic.bmp package/pkgfiles/USRDIR/assets/dvd_classic.bmp

pkg: prepare-package $(TARGET).pkg
	test -s $(TARGET).pkg

test:
	mkdir -p $(BUILD)
	$(HOST_CXX) -std=c++11 -Wall -Wextra -Werror -pedantic -Isrc tests/test_motion.cpp -o $(BUILD)/test_motion
	./$(BUILD)/test_motion

audit:
	python3 tools/audit_source.py

clean:
	rm -rf $(BUILD) src/*.o $(TARGET).elf $(TARGET).self $(TARGET).fake.self $(TARGET).pkg $(TARGET).gnpdrm.pkg
